#!/usr/bin/env python3
"""
Build a slim offline SQLite food database for Yakitate Calorie Tracker.

Schema matches OfflineBundleImporter.kt (`offline_foods` table):
  barcode TEXT UNIQUE, name TEXT, brand TEXT,
  kcal_100g REAL, protein REAL, carbs REAL, fat REAL,
  fiber REAL, sugars REAL, saturated_fat REAL, salt REAL,
  sodium_mg REAL, serving_g REAL, serving_label TEXT,
  unit TEXT, extra_nutrients_json TEXT, source TEXT

Modes:
  1) --sample-only: builds a valid slim SQLite DB from curated_foods.json + regional_reference_foods.json.
  2) Full build: filters an Open Food Facts Parquet/JSONL(.gz) export (ODbL) by one or more
     countries (default: en:italy; e.g. --country en:italy en:india) using DuckDB if available
     (or streaming JSONL fallback), and optionally merges:
       - USDA FoodData Central CSV folder (CC0, EU available-carb normalized: max(0, carbs - fiber))
       - IFCT 2017 CSV (--ifct-csv)
       - INDB / Anuvaad CSV (--indb-csv)
       - Swiss FSVO Food Composition CSV (--swiss-fsvo-csv, native Italian names)
       - CREA CSV (--crea-csv, user-supplied)
       - ANSES CIQUAL CSV (--ciqual-csv)
"""

from __future__ import annotations

import argparse
import csv
import gzip
import json
import os
import shutil
import sqlite3
import sys
from pathlib import Path
from typing import Any, Iterable, Optional

SCHEMA_SQL = """
CREATE TABLE IF NOT EXISTS offline_foods (
    barcode TEXT UNIQUE,
    name TEXT NOT NULL,
    brand TEXT NOT NULL DEFAULT '',
    kcal_100g REAL NOT NULL,
    protein REAL NOT NULL,
    carbs REAL NOT NULL,
    fat REAL NOT NULL,
    fiber REAL NOT NULL DEFAULT 0.0,
    sugars REAL NOT NULL DEFAULT 0.0,
    saturated_fat REAL NOT NULL DEFAULT 0.0,
    salt REAL NOT NULL DEFAULT 0.0,
    sodium_mg REAL NOT NULL DEFAULT 0.0,
    serving_g REAL NOT NULL DEFAULT 100.0,
    serving_label TEXT NOT NULL DEFAULT '',
    unit TEXT NOT NULL DEFAULT 'g',
    extra_nutrients_json TEXT NOT NULL DEFAULT '{}',
    source TEXT NOT NULL DEFAULT 'OFF_BUNDLE'
);
CREATE INDEX IF NOT EXISTS idx_offline_foods_name ON offline_foods(name);
"""


def init_sqlite(output_path: Path) -> sqlite3.Connection:
    output_path.parent.mkdir(parents=True, exist_ok=True)
    if output_path.exists():
        output_path.unlink()
    conn = sqlite3.connect(str(output_path))
    conn.execute("PRAGMA journal_mode=OFF;")
    conn.execute("PRAGMA synchronous=OFF;")
    conn.executescript(SCHEMA_SQL)
    return conn


def insert_rows(conn: sqlite3.Connection, rows: Iterable[tuple[Any, ...]]) -> int:
    sql = """
        INSERT OR IGNORE INTO offline_foods
        (barcode, name, brand, kcal_100g, protein, carbs, fat, fiber, sugars, saturated_fat, salt, sodium_mg, serving_g, serving_label, unit, extra_nutrients_json, source)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    """
    cur = conn.cursor()
    batch: list[tuple[Any, ...]] = []
    count = 0
    for row in rows:
        batch.append(row)
        if len(batch) >= 2000:
            cur.executemany(sql, batch)
            count += len(batch)
            batch.clear()
    if batch:
        cur.executemany(sql, batch)
        count += len(batch)
    conn.commit()
    return count


def infer_unit(raw_unit: Any = None, serving_label: str = "", name: str = "") -> str:
    if isinstance(raw_unit, str) and raw_unit.strip().lower() in ("ml", "milliliter", "millilitre", "l", "cl"):
        return "ml"
    s = f"{serving_label}".lower()
    if any(tok in s for tok in (" ml", "ml)", " cl", " l ", "liter", "litre")):
        return "ml"
    n = name.lower()
    liquid_hints = ("milk", "latte", "juice", "succo", "spremuta", "broth", "brodo", "passata",
                    "wine", "vino", "beer", "birra", "tea", "chai", "coffee", "caffè", "cappuccino",
                    "espresso", "lassi", "chaas", "rasam", "oil", "olio", "aceto", "vinegar", "soda",
                    "cola", "tonica", "water", "acqua", "kefir")
    if any(h in n for h in liquid_hints) and not any(s_hint in n for s_hint in ("bread", "biscuit", "cake", "cookie", "cheese", "chocolate", "cioccolat", "powder", "polvere")):
        return "ml"
    return "g"


def load_curated_rows(curated_json: Path, default_source: str = "CURATED_BUNDLE") -> list[tuple[Any, ...]]:
    data = json.loads(curated_json.read_text(encoding="utf-8"))
    rows = []
    for item in data:
        srv = safe_float(item.get("servingG"), 100.0) or 100.0
        unit = infer_unit(item.get("unit"), str(item.get("servingLabel") or ""), item["name"])
        srv_label = str(item.get("servingLabel") or f"{int(round(srv))} {unit}")
        sodium_mg = safe_float(item.get("sodiumMg"), 0.0)
        salt = safe_float(item.get("salt"), 0.0)
        if salt <= 0.0 and sodium_mg > 0.0:
            salt = round(sodium_mg / 400.0, 4)
        elif sodium_mg <= 0.0 and salt > 0.0:
            sodium_mg = round(salt * 400.0, 2)
        extras_obj: dict[str, Any] = {}
        if item.get("caffeineMg") is not None:
            extras_obj["caffeine_mg"] = safe_float(item.get("caffeineMg"))
        rows.append((
            None,
            item["name"],
            item.get("brand", ""),
            safe_float(item.get("kcal")),
            safe_float(item.get("protein")),
            safe_float(item.get("carbs")),
            safe_float(item.get("fat")),
            safe_float(item.get("fiber"), 0.0),
            safe_float(item.get("sugars"), 0.0),
            safe_float(item.get("satFat"), 0.0),
            salt,
            sodium_mg,
            srv,
            srv_label,
            unit,
            json.dumps(extras_obj) if extras_obj else "{}",
            str(item.get("source") or default_source),
        ))
    return rows


def safe_float(val: Any, default: float = 0.0) -> float:
    if val is None or val == "":
        return default
    try:
        s = str(val).strip().replace(",", ".")
        f = float(s)
        return f if f >= 0.0 else default
    except (TypeError, ValueError):
        return default


def _first_float(row: dict[str, Any], candidates: Iterable[str]) -> Optional[float]:
    lower_map = {k.strip().lower(): v for k, v in row.items() if k is not None}
    for c in candidates:
        val = lower_map.get(c.lower())
        if val is not None and str(val).strip() not in ("", "-", "NA", "N/A", "tr", "Tr", "<0.1"):
            try:
                num = float(str(val).strip().replace(",", ".").replace("<", "").strip())
                if num >= 0.0:
                    return num
            except ValueError:
                continue
    return None


def _first_str(row: dict[str, Any], candidates: Iterable[str]) -> str:
    lower_map = {k.strip().lower(): v for k, v in row.items() if k is not None}
    for c in candidates:
        val = lower_map.get(c.lower())
        if val is not None and str(val).strip():
            return str(val).strip()
    return ""


def load_off_via_duckdb(off_path: str, countries: list[str], limit: int) -> list[tuple[Any, ...]]:
    import duckdb  # type: ignore

    con = duckdb.connect()
    if countries:
        country_clauses = " OR ".join(f"list_contains(countries_tags, '{c}')" for c in countries)
        where_country = f"({country_clauses}) AND"
    else:
        where_country = ""
    query = f"""
        SELECT
            CAST(code AS VARCHAR) AS barcode,
            COALESCE(
                NULLIF(list_extract([x.text FOR x IN product_name WHERE x.lang = 'it'], 1), ''),
                NULLIF(list_extract([x.text FOR x IN product_name WHERE x.lang = 'en'], 1), ''),
                NULLIF(list_extract([x.text FOR x IN product_name WHERE x.lang = 'main'], 1), ''),
                NULLIF(list_extract([x.text FOR x IN product_name], 1).text, '')
            ) AS name,
            COALESCE(brands, '') AS brand,
            list_extract([n."100g" FOR n IN nutriments WHERE n.name = 'energy-kcal'], 1) AS kcal_100g,
            list_extract([n."100g" FOR n IN nutriments WHERE n.name = 'proteins'], 1) AS protein,
            list_extract([n."100g" FOR n IN nutriments WHERE n.name = 'carbohydrates'], 1) AS carbs,
            list_extract([n."100g" FOR n IN nutriments WHERE n.name = 'fat'], 1) AS fat,
            list_extract([n."100g" FOR n IN nutriments WHERE n.name = 'fiber'], 1) AS fiber,
            list_extract([n."100g" FOR n IN nutriments WHERE n.name = 'sugars'], 1) AS sugars,
            list_extract([n."100g" FOR n IN nutriments WHERE n.name = 'saturated-fat'], 1) AS saturated_fat,
            list_extract([n."100g" FOR n IN nutriments WHERE n.name = 'salt'], 1) AS salt,
            list_extract([n."100g" FOR n IN nutriments WHERE n.name = 'sodium'], 1) AS sodium_g,
            COALESCE(TRY_CAST(serving_quantity AS DOUBLE), 100.0) AS serving_g,
            COALESCE(serving_size, '') AS serving_size
        FROM read_parquet('{off_path}')
        WHERE {where_country}
          code IS NOT NULL
        LIMIT {int(limit)}
    """
    rows: list[tuple[Any, ...]] = []
    for r in con.execute(query).fetchall():
        barcode, name, brand, kcal, p, c, f, fib, sug, sat, salt, sodium_g, srv, srv_size = r
        if not barcode or not name or kcal is None:
            continue
        salt_f = safe_float(salt)
        sodium_mg = safe_float(sodium_g) * 1000.0 if sodium_g is not None else salt_f * 400.0
        if salt_f <= 0.0 and sodium_mg > 0.0:
            salt_f = sodium_mg / 400.0
        srv_f = safe_float(srv, 100.0) or 100.0
        unit = infer_unit(None, str(srv_size or ""), str(name))
        srv_label = str(srv_size or "").strip() or f"{int(round(srv_f))} {unit}"
        rows.append((
            str(barcode).strip(),
            str(name).strip(),
            str(brand or "").strip(),
            safe_float(kcal),
            safe_float(p),
            safe_float(c),
            safe_float(f),
            safe_float(fib),
            safe_float(sug),
            safe_float(sat),
            salt_f,
            sodium_mg,
            srv_f,
            srv_label,
            unit,
            "{}",
            "OFF_BUNDLE",
        ))
    return rows


def iter_off_jsonl(off_path: Path, countries: list[str], limit: int) -> Iterable[tuple[Any, ...]]:
    opener = gzip.open if off_path.suffix == ".gz" else open
    wanted = set(countries)
    yielded = 0
    with opener(off_path, "rt", encoding="utf-8", errors="ignore") as fh:
        for line in fh:
            if yielded >= limit:
                break
            line = line.strip()
            if not line:
                continue
            try:
                obj = json.loads(line)
            except json.JSONDecodeError:
                continue
            tags = set(obj.get("countries_tags") or [])
            if wanted and not (wanted & tags):
                continue
            barcode = str(obj.get("code") or "").strip()
            name = (obj.get("product_name_it") or obj.get("product_name_en") or obj.get("product_name") or "").strip()
            nutriments = obj.get("nutriments") or {}
            kcal = nutriments.get("energy-kcal_100g")
            if not barcode or not name or kcal is None:
                continue
            salt_f = safe_float(nutriments.get("salt_100g"))
            sodium_raw = nutriments.get("sodium_100g")
            sodium_mg = safe_float(sodium_raw) * 1000.0 if sodium_raw is not None else salt_f * 400.0
            if salt_f <= 0.0 and sodium_mg > 0.0:
                salt_f = sodium_mg / 400.0
            srv_f = safe_float(obj.get("serving_quantity"), 100.0) or 100.0
            srv_size = str(obj.get("serving_size") or "").strip()
            unit = infer_unit(None, srv_size, name)
            srv_label = srv_size or f"{int(round(srv_f))} {unit}"
            extras_obj: dict[str, Any] = {}
            caff = nutriments.get("caffeine_100g")
            if caff is not None and safe_float(caff) > 0.0:
                extras_obj["caffeine_mg"] = round(safe_float(caff) * 1000.0, 2)
            yielded += 1
            yield (
                barcode,
                name,
                str(obj.get("brands") or "").strip(),
                safe_float(kcal),
                safe_float(nutriments.get("proteins_100g")),
                safe_float(nutriments.get("carbohydrates_100g")),
                safe_float(nutriments.get("fat_100g")),
                safe_float(nutriments.get("fiber_100g")),
                safe_float(nutriments.get("sugars_100g")),
                safe_float(nutriments.get("saturated-fat_100g")),
                salt_f,
                sodium_mg,
                srv_f,
                srv_label,
                unit,
                json.dumps(extras_obj) if extras_obj else "{}",
                "OFF_BUNDLE",
            )


def load_usda_csv_dir(usda_dir: Path) -> list[tuple[Any, ...]]:
    """
    Parses a USDA FoodData Central CSV folder containing food.csv and food_nutrient.csv.
    Applies EU available-carb conversion: available_carbs = max(0, total_carbs - fiber).
    Nutrient IDs: 1008=Energy(kcal), 1003=Protein, 1005=Carbs, 1004=Fat, 1079=Fiber,
                  2000=Sugars, 1258=Saturated Fat, 1093=Sodium(mg), 1057=Caffeine(mg).
    """
    food_csv = usda_dir / "food.csv"
    nutrient_csv = usda_dir / "food_nutrient.csv"
    if not food_csv.exists() or not nutrient_csv.exists():
        raise FileNotFoundError(f"Expected food.csv and food_nutrient.csv in {usda_dir}")

    foods: dict[str, str] = {}
    with food_csv.open("r", encoding="utf-8", errors="ignore") as f:
        for row in csv.DictReader(f):
            data_type = (row.get("data_type") or "").lower()
            if data_type in ("foundation_food", "sr_legacy_food", ""):
                fdc_id = row.get("fdc_id", "").strip()
                desc = (row.get("description") or "").strip()
                if fdc_id and desc:
                    foods[fdc_id] = desc

    macros: dict[str, dict[str, float]] = {}
    target_ids = {
        "1008": "kcal", "1003": "p", "1005": "c", "1004": "f",
        "1079": "fiber", "2000": "sugars", "1258": "sat",
        "1093": "sodium_mg", "1057": "caffeine_mg",
    }
    with nutrient_csv.open("r", encoding="utf-8", errors="ignore") as f:
        for row in csv.DictReader(f):
            fdc_id = row.get("fdc_id", "").strip()
            nid = row.get("nutrient_id", "").strip()
            if fdc_id in foods and nid in target_ids:
                bucket = macros.setdefault(fdc_id, {})
                bucket[target_ids[nid]] = safe_float(row.get("amount"))

    rows: list[tuple[Any, ...]] = []
    for fdc_id, desc in foods.items():
        m = macros.get(fdc_id)
        if not m or "kcal" not in m:
            continue
        fiber = m.get("fiber", 0.0)
        eu_carbs = max(0.0, m.get("c", 0.0) - fiber)
        sodium_mg = m.get("sodium_mg", 0.0)
        salt = round(sodium_mg / 400.0, 4) if sodium_mg > 0.0 else 0.0
        unit = infer_unit(None, "", desc)
        extras_obj: dict[str, Any] = {}
        if m.get("caffeine_mg", 0.0) > 0.0:
            extras_obj["caffeine_mg"] = round(m["caffeine_mg"], 2)
        rows.append((
            None,
            desc,
            "USDA FoodData Central",
            m.get("kcal", 0.0),
            m.get("p", 0.0),
            round(eu_carbs, 2),
            m.get("f", 0.0),
            fiber,
            m.get("sugars", 0.0),
            m.get("sat", 0.0),
            salt,
            sodium_mg,
            100.0,
            f"100 {unit}",
            unit,
            json.dumps(extras_obj) if extras_obj else "{}",
            "USDA_BUNDLE",
        ))
    return rows


def load_generic_comp_csv(
    csv_path: Path,
    source_tag: str,
    default_brand: str,
    name_cols: tuple[str, ...],
    kcal_cols: tuple[str, ...],
    protein_cols: tuple[str, ...],
    carb_cols: tuple[str, ...],
    fat_cols: tuple[str, ...],
    fiber_cols: tuple[str, ...],
    sugars_cols: tuple[str, ...],
    sat_cols: tuple[str, ...],
    sodium_mg_cols: tuple[str, ...],
    salt_cols: tuple[str, ...] = ("salt", "sale", "sel"),
    delimiter: Optional[str] = None,
    subtract_fiber_from_carbs: bool = False,
) -> list[tuple[Any, ...]]:
    rows: list[tuple[Any, ...]] = []
    with csv_path.open("r", encoding="utf-8-sig", errors="ignore") as f:
        sample = f.read(4096)
        f.seek(0)
        if delimiter is None:
            delimiter = ";" if sample.count(";") > sample.count(",") else ","
        reader = csv.DictReader(f, delimiter=delimiter)
        for raw in reader:
            name = _first_str(raw, name_cols)
            kcal = _first_float(raw, kcal_cols)
            if not name or kcal is None:
                continue
            fiber = _first_float(raw, fiber_cols) or 0.0
            carbs = _first_float(raw, carb_cols) or 0.0
            if subtract_fiber_from_carbs:
                carbs = max(0.0, carbs - fiber)
            sodium_mg = _first_float(raw, sodium_mg_cols)
            salt = _first_float(raw, salt_cols)
            if sodium_mg is None and salt is not None:
                sodium_mg = salt * 400.0
            elif salt is None and sodium_mg is not None:
                salt = sodium_mg / 400.0
            sodium_mg_val = sodium_mg or 0.0
            salt_val = salt or 0.0
            unit = infer_unit(None, "", name)
            rows.append((
                None,
                name,
                default_brand,
                kcal,
                _first_float(raw, protein_cols) or 0.0,
                round(carbs, 2),
                _first_float(raw, fat_cols) or 0.0,
                fiber,
                _first_float(raw, sugars_cols) or 0.0,
                _first_float(raw, sat_cols) or 0.0,
                round(salt_val, 4),
                round(sodium_mg_val, 2),
                100.0,
                f"100 {unit}",
                unit,
                "{}",
                source_tag,
            ))
    return rows


def main() -> int:
    repo_root = Path(__file__).resolve().parent.parent
    default_curated = repo_root / "app/src/main/assets/curated_foods.json"
    default_regional = repo_root / "app/src/main/assets/regional_reference_foods.json"
    default_out = repo_root / "app/src/main/assets/offline_food_bundle.db"

    parser = argparse.ArgumentParser(description="Build slim offline SQLite food bundle for Yakitate.")
    parser.add_argument("--sample-only", action="store_true", help="Only build from curated + regional reference JSONs")
    parser.add_argument("--curated-json", type=Path, default=default_curated)
    parser.add_argument("--regional-json", type=Path, default=default_regional)
    parser.add_argument("--off-input", type=str, default=None, help="Path or URL to Open Food Facts Parquet or JSONL(.gz)")
    parser.add_argument("--country", nargs="+", default=["en:italy"], help="One or more OFF countries_tags (e.g. en:italy en:india)")
    parser.add_argument("--off-limit", type=int, default=150000, help="Max OFF rows to include")
    parser.add_argument("--usda-dir", type=Path, default=None, help="Directory with USDA food.csv and food_nutrient.csv (EU carb normalized)")
    parser.add_argument("--ifct-csv", type=Path, default=None, help="Indian Food Composition Tables (IFCT 2017) CSV")
    parser.add_argument("--indb-csv", type=Path, default=None, help="Indian Nutrient Databank (INDB / Anuvaad) CSV")
    parser.add_argument("--swiss-fsvo-csv", type=Path, default=None, help="Swiss FSVO Food Composition CSV (Italian names supported)")
    parser.add_argument("--crea-csv", type=Path, default=None, help="User-supplied CREA Italian food composition CSV")
    parser.add_argument("--ciqual-csv", type=Path, default=None, help="ANSES CIQUAL French food composition CSV")
    parser.add_argument("--output", type=Path, default=default_out, help="Output SQLite .db path")
    args = parser.parse_args()

    conn = init_sqlite(args.output)
    total = 0

    if args.curated_json.exists():
        total += insert_rows(conn, load_curated_rows(args.curated_json, "CURATED_BUNDLE"))
    if args.regional_json.exists():
        total += insert_rows(conn, load_curated_rows(args.regional_json, "REGIONAL_BUNDLE"))

    if not args.sample_only and args.off_input:
        if args.off_input.endswith(".parquet") or "parquet" in args.off_input:
            total += insert_rows(conn, load_off_via_duckdb(args.off_input, args.country, args.off_limit))
        else:
            total += insert_rows(conn, iter_off_jsonl(Path(args.off_input), args.country, args.off_limit))

    if not args.sample_only and args.usda_dir:
        total += insert_rows(conn, load_usda_csv_dir(args.usda_dir))

    if not args.sample_only and args.ifct_csv:
        total += insert_rows(conn, load_generic_comp_csv(
            args.ifct_csv, "IFCT_BUNDLE", "IFCT 2017 (India)",
            name_cols=("name", "food_name", "food name", "description"),
            kcal_cols=("energy_kcal", "kcal", "enerc", "energy (kcal)"),
            protein_cols=("protein_g", "protein", "protcnt", "protein (g)"),
            carb_cols=("carbohydrates_g", "carb_g", "carbs", "choavldf", "carbohydrate (g)"),
            fat_cols=("fat_g", "fat", "fatce", "total fat (g)"),
            fiber_cols=("fiber_g", "fibre_g", "fiber", "fibtg", "dietary fibre (g)"),
            sugars_cols=("sugars_g", "freesug_g", "sugars"),
            sat_cols=("sat_fat_g", "fasat", "saturated_fat"),
            sodium_mg_cols=("sodium_mg", "na", "sodium (mg)"),
        ))

    if not args.sample_only and args.indb_csv:
        total += insert_rows(conn, load_generic_comp_csv(
            args.indb_csv, "INDB_BUNDLE", "INDB / Anuvaad (India)",
            name_cols=("food_name", "food name", "name", "recipe_name"),
            kcal_cols=("energy_kcal", "unit_serving_energy_kcal", "kcal"),
            protein_cols=("protein_g", "unit_serving_protein_g", "protein"),
            carb_cols=("carb_g", "carbohydrates_g", "carbs"),
            fat_cols=("fat_g", "unit_serving_fat_g", "fat"),
            fiber_cols=("fibre_g", "fiber_g", "fiber"),
            sugars_cols=("freesugar_g", "sugars_g", "sugars"),
            sat_cols=("sfa_g", "saturated_fat_g", "sat_fat"),
            sodium_mg_cols=("sodium_mg", "sodium"),
        ))

    if not args.sample_only and args.swiss_fsvo_csv:
        total += insert_rows(conn, load_generic_comp_csv(
            args.swiss_fsvo_csv, "FSVO_BUNDLE", "Swiss FSVO (IT)",
            name_cols=("nome", "name", "name_it", "bezeichnung", "nom"),
            kcal_cols=("energia, chilocalorie (kcal)", "energy_kcal", "kcal", "energie_kcal"),
            protein_cols=("proteine (g)", "protein", "protéines (g)"),
            carb_cols=("carboidrati disponibili (g)", "carbohydrates", "glucides disponibles (g)"),
            fat_cols=("lipidi totali (g)", "fat", "lipides totaux (g)"),
            fiber_cols=("fibra alimentare (g)", "fiber", "fibres alimentaires (g)"),
            sugars_cols=("zuccheri (g)", "sugars", "sucres (g)"),
            sat_cols=("acidi grassi saturi (g)", "saturated_fat", "acides gras saturés (g)"),
            sodium_mg_cols=("sodio (mg)", "sodium_mg", "sodium (mg)"),
            salt_cols=("sale (g)", "salt", "sel (g)"),
        ))

    if not args.sample_only and args.crea_csv:
        total += insert_rows(conn, load_generic_comp_csv(
            args.crea_csv, "CREA_BUNDLE", "CREA (Italy)",
            name_cols=("nome", "alimento", "descrizione", "name"),
            kcal_cols=("energia (kcal)", "energia_kcal", "kcal"),
            protein_cols=("proteine (g)", "proteine", "protein"),
            carb_cols=("carboidrati disponibili (g)", "carboidrati (g)", "carboidrati", "carbs"),
            fat_cols=("lipidi (g)", "grassi (g)", "lipidi", "fat"),
            fiber_cols=("fibra totale (g)", "fibra (g)", "fibra", "fiber"),
            sugars_cols=("zuccheri solubili (g)", "zuccheri (g)", "zuccheri", "sugars"),
            sat_cols=("acidi grassi saturi (g)", "saturi (g)", "saturated_fat"),
            sodium_mg_cols=("sodio (mg)", "sodio", "sodium_mg"),
        ))

    if not args.sample_only and args.ciqual_csv:
        total += insert_rows(conn, load_generic_comp_csv(
            args.ciqual_csv, "CIQUAL_BUNDLE", "ANSES CIQUAL",
            name_cols=("alim_nom_eng", "alim_nom_fr", "name"),
            kcal_cols=("energie, règlement ue n° 1169/2011 (kcal/100 g)", "energy, eu regulation no 1169/2011 (kcal/100 g)", "kcal"),
            protein_cols=("protéines, n x facteur de jones (g/100 g)", "protein, jones factor (g/100 g)", "protein"),
            carb_cols=("glucides (g/100 g)", "carbohydrate (g/100 g)", "carbs"),
            fat_cols=("lipides (g/100 g)", "fat (g/100 g)", "fat"),
            fiber_cols=("fibres alimentaires (g/100 g)", "fibers (g/100 g)", "fiber"),
            sugars_cols=("sucres (g/100 g)", "sugars (g/100 g)", "sugars"),
            sat_cols=("ag saturés (g/100 g)", "fa saturated (g/100 g)", "saturated_fat"),
            sodium_mg_cols=("sodium (mg/100 g)", "sodium_mg"),
            salt_cols=("sel chlorure de sodium (g/100 g)", "salt (g/100 g)"),
        ))

    conn.execute("VACUUM;")
    conn.close()

    size_mb = args.output.stat().st_size / (1024 * 1024)
    print(f"Wrote {total} rows to {args.output} ({size_mb:.2f} MB)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
