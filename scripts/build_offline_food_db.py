#!/usr/bin/env python3
"""
Build a slim offline SQLite food database for Yakitate Calorie Tracker.

Schema matches OfflineBundleImporter.kt (`offline_foods` table):
  barcode TEXT UNIQUE, name TEXT, brand TEXT,
  kcal_100g REAL, protein REAL, carbs REAL, fat REAL,
  fiber REAL, sugars REAL, saturated_fat REAL, salt REAL,
  serving_g REAL, source TEXT

Modes:
  1) --sample-only: builds a valid slim SQLite DB from app/src/main/assets/curated_foods.json.
  2) Full build: filters an Open Food Facts Parquet/JSONL(.gz) export (ODbL) by country
     (default: en:italy) using DuckDB if available (or streaming JSONL fallback), and
     optionally merges USDA FoodData Central CSV files (Foundation / SR Legacy).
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
    serving_g REAL NOT NULL DEFAULT 100.0,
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
        (barcode, name, brand, kcal_100g, protein, carbs, fat, fiber, sugars, saturated_fat, salt, serving_g, source)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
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


def load_curated_rows(curated_json: Path) -> list[tuple[Any, ...]]:
    data = json.loads(curated_json.read_text(encoding="utf-8"))
    rows = []
    for item in data:
        rows.append((
            None,
            item["name"],
            item.get("brand", ""),
            float(item["kcal"]),
            float(item["protein"]),
            float(item["carbs"]),
            float(item["fat"]),
            float(item.get("fiber", 0.0)),
            0.0,
            0.0,
            0.0,
            float(item.get("servingG", 100.0)),
            "CURATED_BUNDLE",
        ))
    return rows


def safe_float(val: Any, default: float = 0.0) -> float:
    if val is None or val == "":
        return default
    try:
        f = float(val)
        return f if f >= 0.0 else default
    except (TypeError, ValueError):
        return default


def load_off_via_duckdb(off_path: str, country: str, limit: int) -> list[tuple[Any, ...]]:
    import duckdb  # type: ignore

    con = duckdb.connect()
    # Open Food Facts Parquet schema stores nutriments array or flattened columns depending on release;
    # handle standard OFF Parquet (`code`, `product_name`, `brands`, `countries_tags`, `nutriments`, `serving_quantity`).
    query = f"""
        SELECT
            CAST(code AS VARCHAR) AS barcode,
            COALESCE(
                NULLIF(list_extract([x.text FOR x IN product_name WHERE x.lang = 'it'], 1), ''),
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
            COALESCE(TRY_CAST(serving_quantity AS DOUBLE), 100.0) AS serving_g
        FROM read_parquet('{off_path}')
        WHERE list_contains(countries_tags, '{country}')
          AND code IS NOT NULL
        LIMIT {int(limit)}
    """
    rows: list[tuple[Any, ...]] = []
    for r in con.execute(query).fetchall():
        barcode, name, brand, kcal, p, c, f, fib, sug, sat, salt, srv = r
        if not barcode or not name or kcal is None:
            continue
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
            safe_float(salt),
            safe_float(srv, 100.0) or 100.0,
            "OFF_BUNDLE",
        ))
    return rows


def iter_off_jsonl(off_path: Path, country: str, limit: int) -> Iterable[tuple[Any, ...]]:
    opener = gzip.open if off_path.suffix == ".gz" else open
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
            tags = obj.get("countries_tags") or []
            if country and country not in tags:
                continue
            barcode = str(obj.get("code") or "").strip()
            name = (obj.get("product_name_it") or obj.get("product_name") or "").strip()
            nutriments = obj.get("nutriments") or {}
            kcal = nutriments.get("energy-kcal_100g")
            if not barcode or not name or kcal is None:
                continue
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
                safe_float(nutriments.get("salt_100g")),
                safe_float(obj.get("serving_quantity"), 100.0) or 100.0,
                "OFF_BUNDLE",
            )


def load_usda_csv_dir(usda_dir: Path) -> list[tuple[Any, ...]]:
    """
    Parses a USDA FoodData Central CSV folder containing food.csv and food_nutrient.csv.
    Nutrient IDs: 1008=Energy(kcal), 1003=Protein, 1005=Carbs, 1004=Fat, 1079=Fiber, 2000=Sugars.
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
    target_ids = {"1008": "kcal", "1003": "p", "1005": "c", "1004": "f", "1079": "fiber", "2000": "sugars"}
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
        rows.append((
            None,
            desc,
            "USDA FoodData Central",
            m.get("kcal", 0.0),
            m.get("p", 0.0),
            m.get("c", 0.0),
            m.get("f", 0.0),
            m.get("fiber", 0.0),
            m.get("sugars", 0.0),
            0.0,
            0.0,
            100.0,
            "USDA_BUNDLE",
        ))
    return rows


def main() -> int:
    repo_root = Path(__file__).resolve().parent.parent
    default_curated = repo_root / "app/src/main/assets/curated_foods.json"
    default_out = repo_root / "app/src/main/assets/offline_food_bundle.db"

    parser = argparse.ArgumentParser(description="Build slim offline SQLite food bundle for Yakitate.")
    parser.add_argument("--sample-only", action="store_true", help="Only build from curated_foods.json (fast local test)")
    parser.add_argument("--curated-json", type=Path, default=default_curated)
    parser.add_argument("--off-input", type=str, default=None, help="Path or URL to Open Food Facts Parquet or JSONL(.gz)")
    parser.add_argument("--country", type=str, default="en:italy", help="OFF countries_tags filter (default: en:italy)")
    parser.add_argument("--off-limit", type=int, default=150000, help="Max OFF rows to include")
    parser.add_argument("--usda-dir", type=Path, default=None, help="Directory with USDA food.csv and food_nutrient.csv")
    parser.add_argument("--output", type=Path, default=default_out, help="Output SQLite .db path")
    args = parser.parse_args()

    conn = init_sqlite(args.output)
    total = 0

    if args.curated_json.exists():
        total += insert_rows(conn, load_curated_rows(args.curated_json))

    if not args.sample_only and args.off_input:
        if args.off_input.endswith(".parquet") or "parquet" in args.off_input:
            total += insert_rows(conn, load_off_via_duckdb(args.off_input, args.country, args.off_limit))
        else:
            total += insert_rows(conn, iter_off_jsonl(Path(args.off_input), args.country, args.off_limit))

    if not args.sample_only and args.usda_dir:
        total += insert_rows(conn, load_usda_csv_dir(args.usda_dir))

    conn.execute("VACUUM;")
    conn.close()

    size_mb = args.output.stat().st_size / (1024 * 1024)
    print(f"Wrote {total} rows to {args.output} ({size_mb:.2f} MB)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
