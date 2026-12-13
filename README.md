<div align="center">
  <img src="app/src/main/res/drawable-nodpi/mascot_avatar.webp" alt="Yakitate Mascot" width="128" />
  <h1>Yakitate (焼きたて) Calorie Tracker</h1>
  <p><strong>Freshly Baked (<em>appena sfornato</em>) local-first Android calorie, macro & micronutrient tracker — built for speed, offline privacy, and everyday Indian + Italian cooking.</strong></p>
  <p>
    <code>com.aftab234.yakitate</code> • Kotlin • Jetpack Compose Material 3 • Room SQLite + FTS4 • CameraX + ML Kit • BYOK Vision AI
  </p>
</div>

<p align="center">
  <img src="app/src/main/res/drawable-nodpi/diary_hero_banner.webp" alt="Yakitate Bakery Hero Banner" width="760" />
</p>

---

## Why *Yakitate*?
In Japanese, ***yakitate* (焼きたて)** means *"freshly baked"* — the equivalent of Italian ***appena sfornato***. Tailored for daily life in Italy (targeted on **Redmi Note 15 Pro 5G / Dimensity 7400-Ultra**) and everyday Indian home cooking across **Odia, Bengali, Bihari, and North Indian** kitchens, Yakitate tracks everything offline on-device without accounts, subscriptions, or cloud lock-in.

---

## Key Features

### 1. 3-Tier Food & Label Scanning
1. **Tier 1 — Offline Barcode + Live Open Food Facts Caching:**
   - CameraX + bundled **ML Kit Barcode Scanner** (EAN-13, EAN-8, UPC-A, UPC-E) searches your local Room SQLite + FTS4 database first.
   - Falls back to live **Open Food Facts API v2** when online and caches products (including sodium, salt, sugars, saturated fat, vitamins, and minerals) locally forever.
2. **Tier 2 — Offline Bounding-Box Label OCR + Atwater Verifier:**
   - Bundled offline **ML Kit Text Recognition v2** clusters OCR boxes by row `(y)` and column `(x)` to separate *per 100 g / 100 ml* from *per porzione / serving* and `kJ` from `kcal`.
   - Runs automated **Atwater energy validation** (`Expected kcal ≈ 4(Protein) + 4(Carbs) + 9(Fat)`) and flags dropped decimals or `kJ`/`kcal` swaps with one-tap fixes plus a side-by-side diff to save local overrides to your **Verified Pantry**.
   - **Unit-aware micronutrient OCR**: automatically captures Italian & English label rows (while ignoring vitamin index digits like `B12`, `D3`, `Omega-3` and `% DV`/`% VNR` values) and normalizes units (`g`, `mg`, `µg`).
3. **Tier 3 — Optional BYOK Plate Vision AI:**
   - Snap or pick a photo of restaurant meals or mixed plates via **Settings → Vision API (BYOK)**.
   - Encrypts your own API keys locally using **AndroidKeyStore (`AES-256-GCM`)** and tries enabled providers in priority order (**OpenRouter `:free`**, **Cloudflare Workers AI**, **Groq**, **Google Gemini**) with automatic fallback on `HTTP 429`.

### 2. Full Health Nutrients, Sodium & Vitamins Tracking
Every label scan, barcode lookup, pantry log, and portion edit tracks macros **and** micronutrients (scaled automatically by grams logged and stored in Room `v2` with `MIGRATION_1_2`):
- **Sodium & Salt Focus:** Explicit `Sodium (mg)` and `Salt (g)` tracking with automatic bidirectional conversion (`salt_g × 400 = sodium_mg`) and visual alerts near the 2,300 mg daily threshold.
- **Heart & Fats:** Sugars, Added Sugars, Saturated Fat, Trans Fat, Monounsaturated Fat, Polyunsaturated Fat, Omega-3, Cholesterol.
- **Electrolytes & Minerals:** Sodium, Salt, Potassium, Calcium, Iron, Magnesium, Zinc, Phosphorus, Iodine, Selenium, Copper, Manganese.
- **Vitamins:** A, C, D, E, K, B1 (Thiamin), B2 (Riboflavin), B3 (Niacin), B5 (Pantothenic Acid), B6, B7 (Biotin), B9 (Folate), B12.
- **Other:** Caffeine.
- View everything cleanly in the expandable **Sodium, Vitamins & Health** card on the **Diary** tab with `% Daily Reference` progress bars, or add/edit any vitamin or mineral manually inside the verification dialog.

### 3. Curated Offline Foods (`309`) & Starter Recipes (`29`)
Filterable right inside the **Pantry & Recipes** tab by cuisine:
- **Bologna Traditional & Bars:** *Tortellini in Brodo*, *Tortellini alla Panna*, *Tagliatelle al Ragù Bolognese*, *Lasagne Verdi*, *Gramigna alla Salsiccia*, *Tortelloni Burro e Salvia*, *Passatelli in Brodo*, *Cotoletta alla Bolognese*, *Tigella / Crescentina* (plain & *Mortadella e Squacquerone*), *Crescentina Fritta / Gnocco Fritto*, *Piadina*, *Pizza al Taglio*, *Tramezzino*, *Torta di Riso Bolognese*, *Gelato Artigianale*, *Cornetto* (crema, cioccolato, pistacchio), *Cappuccino*, *Caffè Macchiato*, *Marocchino*, *Aperol / Campari / Hugo Spritz*, *Pignoletto / Lambrusco*, and *Birra Media*.
- **Bologna Student World Street Food & Drinks:**
  - **Chinese / Tea Shops & Asian Street Food:** *Matcha Latte* (whole or oat/soy), *Brown Sugar / Taro / Oolong / Fruit / Matcha Cheese-Foam Bubble Tea*, *Yakult Green Tea*, *Bao Buns*, *Rogamo (Roujiamo)*, *Jiaozi / Dim Sum Dumplings*, *Wontons in Peanut Chili Sauce*, *Jianbing*, *Chow Mein*, *Riso alla Cantonese*, *Mapo Tofu*, *Ramen*, *Poke Bowls* (*Salmon Avocado*, *Spicy Tuna*, *Tofu Edamame*), *Sushi*, *Onigiri*, and *Kimbap*.
  - **Turkish & Lebanese:** *Döner Kebab Panino / Dürüm / Box*, *Adana & Iskender Kebab*, *Lebanese Chicken & Beef/Lamb Shawarma*, *Falafel Wraps*, *Hummus*, *Baba Ghanoush*, *Tabbouleh*, *Fattoush*, *Kibbeh*, *Lahmacun*, *Baklava*, *Ayran*, and *Lebanese Mint Tea*.
  - **Greek:** *Pita Gyros*, *Chicken & Pork Souvlaki*, *Gyros Plate*, *Tzatziki*, *Moussaka*, *Spanakopita*, *Horiatiki Salad*, *Feta DOP*, and *Grilled Halloumi*.
- **Odia:** *Chitou Pitha*, *Saru Chakuli Pitha*, *Budha Chakuli Pitha*, *Enduri Pitha*, *Manda Pitha*, *Arisa Pitha*, *Kakara Pitha*, *Poda Pitha*, *Odia Dalma*, *Pakhala Bhata*, *Dahi Pakhala*, *Saga Bhaja*, *Santula*, *Aloo Bharta*, *Badi Chura*, *Besara*, *Macha Besara*, *Chingudi Tarkari*, *Mudhi Mansa*, *Chhena Poda*, *Rasabali*.
- **Bengali:** *Luchi*, *Aloor Torkari*, *Beguni*, *Aloo Posto*, *Shukto*, *Cholar Dal*, *Mochar Ghonto*, *Dhokar Dalna*, *Macher Jhol*, *Shorshe Ilish*, *Chingri Malai Curry*, *Kosha Mangsho*, *Dim Kosha*, *Bhuna Khichuri*, *Kolkata Egg Roll*, *Jhal Muri*, *Mishti Doi*, *Rosogolla / Sandesh*.
- **Bihari:** *Litti*, *Aloo Baingan Chokha*, *Sattu Paratha*, *Sattu Sharbat*, *Ghugni*, *Dal Pitha*, *Chura Dahi*, *Kadhi Bari*, *Chana Dal Tadka*, *Kala Chana Ghugni*, *Champaran Mutton Handi*, *Bihari Chicken Bhuna*, *Aloo Bhujia Sabzi*, *Tisi / Alsi Chutney*, *Dhuska*, *Thekua*.
- **North Indian:** *Besan Chilla*, *Moong Dal Chilla*, *Suji / Rava Chilla*, *Oats Besan Chilla*, *Paneer-Stuffed Moong Dal Chilla*, *Poha*, *Vegetable Daliya*, *Soya Keema Matar*, *Palak Paneer*, *Kadai Paneer*, *Tandoori Chicken*, *Chicken Tikka*, *Aloo Jeera*, *Aloo Matar*, *Gobi Paratha*, *Paneer Paratha*, *Chole Bhature*, *Jeera Rice*, *Masala Chai* (+ *Dal Tadka*, *Dal Makhani*, *Rajma*, *Roti*, *Dosa*, *Idli*, *Sambar*, etc.).
- **Indian-Italian & Italian Supermarket Staples:** *Conad / Esselunga* staples (*Parmigiano Reggiano DOP*, *Mozzarella*, *Ricotta*, *Bresaola*, *Olio EVO*, *Passata*), *Italian-Spiced Paneer & Lentil Bolognese*, *Palak Ricotta Penne*, *Desi Masala Chicken Pasta*, *paneer/dal* swaps using local Italian ingredients, plus **29 multi-serving recipes** ready for 1-tap logging.

### 4. Warm Anime Bakery UI & Custom Icon Pack
- Custom **anime-girl bakery chef mascot** launcher icon (`Yakitate`) across adaptive + legacy mipmap densities, custom transparent anime nav & meal slot icons (`Breakfast`, `Lunch`, `Dinner`, `Snack`), and cozy bakery/kitchen hero banners.
- Animated **Oven-Glow Calorie Arc Gauge**, tabular macro progress tiles (`Protein`, `Carbs`, `Fat`, `Fiber`), and warm light/dark Material 3 palettes.

### 5. External Import & Offline SQLite Bundles
- **Settings → External Import:** Import exported meal history `.csv` files via Android's Storage Access Framework (SAF). Preserves dates, `MealSlot` mapping, macros, fiber, sodium, salt, sugars, and saturated fat while automatically skipping duplicates on repeated imports.
- **Settings → Offline Food Database:** Import slim offline `.db` bundles built from Italy Open Food Facts / USDA dumps using [`scripts/build_offline_food_db.py`](scripts/build_offline_food_db.py).

---

## Tech Stack & Project Structure

```text
YakitateCalorieTracker/
├── app/src/main/
│   ├── assets/
│   │   ├── curated_foods.json          # 309 curated Bologna, Indian, regional, Italian & fusion foods
│   │   └── curated_recipes.json        # 29 multi-serving regional, Bologna & fusion starter recipes
│   ├── java/com/aftab234/yakitate/
│   │   ├── data/db/                    # Room v2 (MIGRATION_1_2), FTS4 search, seeders & bundle importer
│   │   ├── data/importer/              # RFC-4180 External CSV parser & deduplicating importer
│   │   ├── data/remote/                # Open Food Facts v2 client (full macro + vitamin extraction)
│   │   ├── data/security/              # AndroidKeyStore AES-256-GCM encrypted BYOK store
│   │   ├── data/vision/                # Multi-provider Vision AI client (OpenRouter/Cloudflare/Groq/Gemini)
│   │   ├── domain/nutrition/           # Canonical NutrientCatalog (sodium/salt, minerals, vitamins A–B12)
│   │   ├── domain/ocr/                 # Row/column OCR parser, Atwater validator & DB diff engine
│   │   └── ui/                         # Jetpack Compose Material 3 screens, anime UI kit & ViewModel
│   └── res/                            # Adaptive + mipmap anime mascot launcher & WebP UI icons
├── scripts/
│   ├── build_offline_food_db.py        # Slim Italy OFF + USDA SQLite bundle builder
│   └── generate_yakitate_anime_assets.py # Custom anime asset utilities
└── .github/workflows/
    ├── ci.yml                          # Gradle unit test + debug APK CI
    └── release.yml                     # Tagged GitHub Release APK builder (Obtainium-compatible)
```

---

## Local Build & Testing

Requires **JDK 21** and **Android SDK (API 36)**:

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
export ANDROID_HOME=~/Library/Android/sdk

# Run all JUnit unit tests
./gradlew testDebugUnitTest

# Build Debug & Release APKs
./gradlew assembleDebug assembleRelease

# Optional: build a sample offline SQLite DB bundle
python3 scripts/build_offline_food_db.py --sample-only --output /tmp/yakitate_sample.db
```

APK outputs:
- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Unsigned Release (R8 minified): `app/build/outputs/apk/release/app-release-unsigned.apk`

---

## GitHub Releases & Obtainium Setup (`aftab234`)

1. Generate an upload/release keystore locally (**never** commit `.jks`/`.keystore` files):
   ```bash
   keytool -genkeypair -v -keystore yakitate-release.jks -alias yakitate \
     -keyalg RSA -keysize 2048 -validity 10000
   base64 -i yakitate-release.jks | pbcopy
   ```
2. In your GitHub repository → **Settings → Secrets and variables → Actions**, add:
   - `KEYSTORE_BASE64`
   - `KEYSTORE_PASSWORD`
   - `KEY_ALIAS`
   - `KEY_PASSWORD`
3. Push a version tag (`git tag v1.0.0 && git push origin v1.0.0`) to trigger [`.github/workflows/release.yml`](.github/workflows/release.yml), which attaches the APK cleanly to the GitHub Release (and falls back to building a signed debug APK if keystore secrets aren't set yet).
4. Add `https://github.com/aftab234/YakitateCalorieTracker` in **Obtainium** on your phone for one-tap APK updates.

---

## Privacy & Credentials
- All food logs, custom pantry items, recipes, and cached barcodes stay **100% locally on-device** in Room SQLite (`yakitate.db`).
- No telemetry, ads, or backend servers.
- Optional Plate AI BYOK keys are encrypted on-device with **AndroidKeyStore (`AES-256-GCM`)** and never stored in GitHub.
