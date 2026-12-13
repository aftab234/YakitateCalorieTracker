# Offline Food Database Builder

`build_offline_food_db.py` creates a slim SQLite file (`offline_foods` table) that **Yakitate** can import directly in **Settings -> Offline Food Database -> Import Offline SQLite (.db)** or bundle into `app/src/main/assets/offline_food_bundle.db` before building the APK.

## 1. Quick Sample Test (No Downloads)
```bash
python3 scripts/build_offline_food_db.py --sample-only --output /tmp/yakitate_sample.db
```

## 2. Full Italy Open Food Facts + USDA Bundle
Install DuckDB (`pip install duckdb`), download the nightly Open Food Facts Parquet export (ODbL) and/or USDA FoodData Central CSVs (Foundation + SR Legacy), and run:
```bash
python3 scripts/build_offline_food_db.py \
  --off-input /path/to/food.parquet \
  --country en:italy \
  --off-limit 150000 \
  --usda-dir /path/to/FoodData_Central_csv \
  --output app/src/main/assets/offline_food_bundle.db
```

Any product you have already verified with the Label OCR scanner (`isVerifiedPantry = 1`) is preserved automatically during import and never overwritten.
