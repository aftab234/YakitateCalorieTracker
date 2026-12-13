<div align="center">
  <img src="app/src/main/res/drawable-nodpi/mascot_avatar.webp" alt="Yakitate Mascot" width="128" />
  <h1>Yakitate (焼きたて) Calorie Tracker</h1>
  <p><strong>Freshly Baked (<em>appena sfornato</em>) local-first Android calorie, macro & micronutrient tracker — built for Bologna locals &amp; UniBo students, Italian home cooking, and regional Indian kitchens.</strong></p>
  <p>
    <code>com.aftab234.yakitate</code> • Kotlin • Jetpack Compose Material 3 • Room SQLite + FTS4 • CameraX + ML Kit • BYOK Vision AI
  </p>
</div>

<p align="center">
  <img src="app/src/main/res/drawable-nodpi/diary_hero_banner.webp" alt="Yakitate Bakery Hero Banner" width="760" />
</p>

---

## Why *Yakitate*?
In Japanese, ***yakitate* (焼きたて)** means *"freshly baked"* — the equivalent of Italian ***appena sfornato***. Designed around life in **Bologna** (targeted on **Redmi Note 15 Pro 5G / Dimensity 7400-Ultra**), it pairs local *trattorie*, bar breakfasts, aperitivo drinks, and University of Bologna (*Via Zamboni / Piazza Verdi / Via Petroni*) student eats (Chinese tea-shop matcha & boba, Turkish kebab, Lebanese shawarma, Greek gyros, bao, ramen, poke) with **Odia, Bengali, Bihari, North Indian**, and **Indian-Italian** home cooking — 100% offline on-device with zero accounts or subscriptions.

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

### 3. Curated Offline Foods (`447`) & Starter Recipes (`34`)

#### Bologna Local, Bakery & Student Food/Drink Expansion (`94` Street/Bar Items + `83` UniBo Canteen Dishes + `55` Bakery & Cafe Items + `11` Starter Recipes)
Built specifically for **Bolognese residents and University of Bologna (UniBo) students**, offline-searchable via FTS4 and filterable with dedicated chips (`Bologna`, `UniBo Canteens` with sub-chips for `Primi Piatti` / `Secondi Piatti` / `Contorni` / `Pane & Extra`, `Bakery & Cafe` with sub-chips for `Breads & Rolls` / `Savory Forno & Bar` / `Sweet Pastries & Cafe`, `Drinks`, `Kebab / Lebanese`, `Greek`, `Chinese / Asian`):
- **Bakery & Cafe — Lidl *Il Forno*, Coop, In's Mercato & Italian Cafes (`55` items):** Filterable in **Kitchen & Pantry** via `Bakery & Cafe` and its 3 sub-chips:
  - **Breads & Rolls (`14`):** *Baguette / Filone Rustico*, *Ciabatta Italiana*, *Rosetta / Michetta*, *Panino all'Olio / Tartaruga*, *Panino ai Cereali e Semi*, *Panino ai Semi di Zucca (Lidl)*, *Pane Casereccio / Pugliese*, *Pane di Segale / 5 Cereali*, *Brezel / Pretzel Salato (Lidl)*, *Laugenstange / Brezel al Formaggio (Lidl)*, *Pan Bauletto Bianco & Integrale*, *Grissini Torinesi*, and *Taralli Pugliesi*.
  - **Savory Forno & Bar (`12`):** *Pizzetta Sfoglia al Pomodoro*, *Pizzetta Margherita da Banco*, *Focaccia Bianca al Rosmarino*, *Focaccia con Pomodorini e Olive*, *Fagottino / Rustico Würstel*, *Sfoglia Spinaci e Ricotta*, *Sfoglia Prosciutto e Formaggio*, *Calzone al Forno*, *Panzerotto Fritto*, *Schiacciata Romana*, *Toast Classico Prosciutto e Formaggio*, and *Panino Caprese*.
  - **Sweet Pastries & Cafe (`29`):** *Cornetto Integrale al Miele*, *Cornetto all'Albicocca*, *Cornetto Vegano ai Frutti di Bosco*, *Pain au Chocolat / Saccottino*, *Girella all'Uvetta*, *Treccia Noci Pecan e Acero (Lidl)*, *Sfoglia alla Mela / Strudel*, *Ventaglio / Prussiana*, *Bombolone / Krapfen (Crema & Cioccolato)*, *Ciambella Fritta*, *Donut Glassato*, *Muffin (Cioccolato & Mirtilli)*, *Cookie*, *Brownie*, *Cinnamon Roll*, *Pastel de Nata (Lidl)*, *Sfogliatella*, *Cannolo Siciliano*, *Crostata (Marmellata & Nutella)*, *Torta della Nonna*, *Torta di Mele*, *Tiramisù Monoporzione*, *Bignè alla Crema*, *Plumcake allo Yogurt*, *Biscotti Frollini / Cantucci*, and *Raviola Bolognese*.
- **Bologna University Canteens (Mensa UniBo / ER.GO — `83` items + `5` meal combos):** Categorized cleanly in **Kitchen & Pantry** via the `UniBo Canteens` chip and course sub-filters (`All Mensa`, `Primi Piatti`, `Secondi Piatti`, `Contorni`, `Pane & Extra`):
  - **Primi Piatti (`23`):** *Spaghetti aglio, olio e peperoncino*, *Ravioli di magro pasticciati*, *Mezzi rigatoni all'amatriciana*, *Risotto funghi e piselli*, *Penne pesto di radicchio rosso, ricotta e pomodori secchi*, *Risotto speck e funghi*, *Farfalle con broccoli*, *Rigatoni alla pancetta*, *Sedani, zucchine e mandorle tostate*, *Gnocchetti sardi prosciutto e formaggio*, *Farfalle alle cozze / vongole*, *Risotto alla milanese*, *Orecchiette con cime di rapa e pancetta*, *Penne al ragù di lenticchie*, *Maccheroni zucca e salsiccia*, *Farrotto radicchio e asiago*, *Maccheroni manzo e carciofi*, *Cannelloni ricotta e spinaci*, *Raviolini di magro burro e salvia*, *Fusilli cavolfiore, prosciutto e mandorle*, *Mezzi rigatoni prosciutto e noci*, *Gnocchi alla sorrentina*, and *Penne alle vongole*.
  - **Secondi Piatti (`30`):** Vegetarian bakes & mains (*Sformato legumi e cereali*, *Sformato di spinaci e patate*, *Sformato di zucchine*, *Sformato di zola e zucca*, *Gâteau di ceci con zucca*, *Sfogliata vegetariana*, *Feta al forno con olive nere*, *Frittata di peperoni e scamorza*, *Frittata di cipolle*, *Hamburger vegetariano di legumi e formaggi*, *Hamburger vegetariano di verdure e funghi*, *Falafel di ceci*, *Polpette di verdure*), fish (*Impanata di pesce*, *Merluzzo in crosta*, *Filetto di trota alla mugnaia*, *Filetto di persico impanato*), and meat/grill (*Hamburger di manzo alla griglia*, *Salsiccia in umido*, *Arrosto di vitello / tacchino alle erbe*, *Porchetta / Maiale alla griglia*, *Spiedini di carne tacchino e suino*, *Bocconcini di pollo alle erbe e pomodoro*, *Carne mista con funghi e zucca*, *Spezzatino di tacchino, curcuma e peperoni*, *Spezzatino di manzo con funghi*, *Sovracosce di pollo alla paprika*, *Lonza mele e cipolle*, *Arrosto di lonza con crema di zucca*, *Lonza al latte*).
  - **Contorni (`26`):** *Carote brasate / al vapore*, *Carote al sesamo*, *Fagiolini cotti con olio d'oliva*, *Fagiolini e patate lessi*, *Broccoli al vapore / gratinati / con acciughe*, *Broccoli e cavolfiore*, *Cavolfiore arrosto*, *Cavolini di Bruxelles*, *Bieta coste al vapore / al burro*, *Misto legumi (fagioli, ceci e mais)*, *Caponata di verdure*, *Zucca arrosto al timo*, *Zucca e patate*, *Verza stufata*, *Finocchi all'olio*, *Radicchio stufato / grigliato*, *Melanzane all'olio*, *Rape rosse con olio*, *Piselli brasati / con pancetta*, *Insalata saltata*, *Patate arrosto al rosmarino*, *Patatine fritte*, and *Insalatona Mensa*.
  - **Pane & Extra (`4`):** *Pane integrale*, *Pane bianco*, and organic *Yogurt intero biologico Vipiteno* (*bianco* & *alla frutta*).
  - **`5` UniBo Canteen Meal Combos (`[Bologna Canteens]` filter):** *Mensa Ridotto Secondo — Trota alla Mugnaia & Verza*, *Mensa Ridotto Secondo — Sformato Legumi & Carote*, *Mensa Ridotto Secondo — Feta al Forno & Misto Legumi*, *Mensa Ridotto Secondo — Falafel di Ceci & Zucca*, and *Mensa Completo — Spaghetti Aglio Olio & Filetto di Persico*.
- **Traditional Bolognese & Italian Bars (`26` items):** *Tortellini in Brodo*, *Tortellini alla Panna*, *Tagliatelle al Ragù Bolognese*, *Lasagne Verdi alla Bolognese*, *Gramigna alla Salsiccia*, *Tortelloni Ricotta e Spinaci (Burro e Salvia)*, *Passatelli in Brodo*, *Cotoletta alla Bolognese (Petroniana)*, *Tigella / Crescentina* (plain & *Mortadella e Squacquerone*), *Crescentina Fritta / Gnocco Fritto*, *Mortadella Bologna IGP*, *Squacquerone di Romagna DOP*, *Piadina* (*Squacquerone, Prosciutto Crudo & Rucola*, *Vegetariana*), *Pizza al Taglio* (*Margherita*, *Diavola*, *Patate e Rosmarino*), *Panino con Mortadella*, *Tramezzino Tonno e Maionese*, *Focaccia Farcita*, *Cornetto* (*Crema / Cioccolato*, *Pistacchio*), *Torta di Riso Bolognese*, and *Gelato Artigianale* (*Crema / Pistacchio*, *Frutta / Sorbetto*).
- **Drinks — Chinese Tea Shops, Bar Coffee & Aperitivo (`20` items):** *Matcha Latte* (whole milk or unsweetened oat/soy), *Brown Sugar / Taro / Oolong / Fruit / Matcha Cheese-Foam Bubble Tea*, *Yakult Green Tea*, *Caffè Macchiato*, *Caffè Americano*, *Latte Macchiato*, *Oat Cappuccino*, *Marocchino / Caffè al Ginseng*, *Spremuta d'Arancia Fresca*, *Aperol / Campari / Hugo Spritz*, *Pignoletto / Lambrusco Emilia*, *Birra Media*, and *Ayran*.
- **Turkish & Lebanese Street Food (`18` items):** *Turkish Döner Kebab Panino*, *Dürüm / Piadina Kebab*, *Kebab Box / Vaschetta*, *Adana Kebab Plate*, *Iskender Kebab*, *Lebanese Chicken Shawarma Wrap*, *Lebanese Beef / Lamb Shawarma Wrap*, *Falafel Wrap* & *Crispy Falafel*, *Hummus*, *Baba Ghanoush / Moutabal*, *Tabbouleh*, *Fattoush*, *Kibbeh*, *Lahmacun*, *Arabic Pita*, *Baklava*, and *Lebanese Mint Tea*.
- **Greek Tavernas & Street Food (`10` items):** *Greek Pita Gyros*, *Chicken & Pork Souvlaki Skewers*, *Greek Gyros Plate*, *Tzatziki*, *Moussaka*, *Spanakopita*, *Horiatiki / Greek Village Salad*, *Feta Cheese DOP*, and *Grilled Halloumi*.
- **Chinese Shops, Street Food, Ramen, Sushi & Poke (`20` items):** *Steamed Pork / Char Siu Bao*, *Steamed Veggie Bao*, *Rogamo / Roujiamo*, *Jiaozi*, *Crystal Dim Sum Dumplings*, *Wontons in Peanut & Chili Sauce*, *Jianbing*, *Chow Mein*, *Riso alla Cantonese*, *Mapo Tofu*, *Pollo alle Mandorle*, *Tonkotsu Ramen*, *Shoyu / Miso Ramen*, *Poke Bowls* (*Salmon Avocado*, *Spicy Tuna / Salmon*, *Tofu & Edamame*), *Salmon Nigiri*, *Uramaki*, *Onigiri*, and *Kimbap*.
- **`6` Bologna Starter Meal Recipes (`[Bologna]` filter):**
  - *Bologna Aperitivo & Tigelle Plate*
  - *UniBo Student Salmon Poke Bowl*
  - *Lebanese Falafel, Hummus & Tabbouleh Plate*
  - *Greek Chicken Souvlaki, Pita & Tzatziki Meal*
  - *Bologna Bar Breakfast (Cappuccino & Cornetto)*
  - *Chinese Shop Matcha Latte & Bao Snack*

#### Indian Regional, Italian-Indian Fusion & Whole Foods (`215` Items + `23` Starter Recipes)
Filterable with `Odia`, `Bengali`, `Bihari`, `North Indian`, `Indian`, `Indian-Italian`, and `Italian / Whole` chips:
- **Odia:** *Chitou Pitha*, *Saru Chakuli Pitha*, *Budha Chakuli Pitha*, *Enduri Pitha*, *Manda Pitha*, *Arisa Pitha*, *Kakara Pitha*, *Poda Pitha*, *Odia Dalma*, *Pakhala Bhata*, *Dahi Pakhala*, *Saga Bhaja*, *Santula*, *Aloo Bharta*, *Badi Chura*, *Besara*, *Macha Besara*, *Chingudi Tarkari*, *Mudhi Mansa*, *Chhena Poda*, *Rasabali*.
- **Bengali:** *Luchi*, *Aloor Torkari*, *Beguni*, *Aloo Posto*, *Shukto*, *Cholar Dal*, *Mochar Ghonto*, *Dhokar Dalna*, *Macher Jhol*, *Shorshe Ilish*, *Chingri Malai Curry*, *Kosha Mangsho*, *Dim Kosha*, *Bhuna Khichuri*, *Kolkata Egg Roll*, *Jhal Muri*, *Mishti Doi*, *Rosogolla / Sandesh*.
- **Bihari:** *Litti*, *Aloo Baingan Chokha*, *Sattu Paratha*, *Sattu Sharbat*, *Ghugni*, *Dal Pitha*, *Chura Dahi*, *Kadhi Bari*, *Chana Dal Tadka*, *Kala Chana Ghugni*, *Champaran Mutton Handi*, *Bihari Chicken Bhuna*, *Aloo Bhujia Sabzi*, *Tisi / Alsi Chutney*, *Dhuska*, *Thekua*.
- **North Indian:** *Besan Chilla*, *Moong Dal Chilla*, *Suji / Rava Chilla*, *Oats Besan Chilla*, *Paneer-Stuffed Moong Dal Chilla*, *Poha*, *Vegetable Daliya*, *Soya Keema Matar*, *Palak Paneer*, *Kadai Paneer*, *Tandoori Chicken*, *Chicken Tikka*, *Aloo Jeera*, *Aloo Matar*, *Gobi Paratha*, *Paneer Paratha*, *Chole Bhature*, *Jeera Rice*, *Masala Chai* (+ *Dal Tadka*, *Dal Makhani*, *Rajma*, *Roti*, *Dosa*, *Idli*, *Sambar*, etc.).
- **Indian-Italian & Italian Supermarket Staples:** *Conad / Esselunga* staples (*Parmigiano Reggiano DOP*, *Mozzarella*, *Ricotta*, *Bresaola*, *Olio EVO*, *Passata*), *Italian-Spiced Paneer & Lentil Bolognese*, *Palak Ricotta Penne*, *Desi Masala Chicken Pasta*, *paneer/dal* swaps using local Italian ingredients, plus **34 total starter recipes** ready for 1-tap logging.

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
│   │   ├── curated_foods.json          # 447 curated Bologna, Mensa UniBo, Bakery, Indian & fusion foods
│   │   └── curated_recipes.json        # 34 multi-serving regional, Bologna, Mensa & fusion starter recipes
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
