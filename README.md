<div align="center">
  <img src="docs/assets/mascot_new_year_avatar.png" alt="Yakitate New Year Baker Mascot" width="144" />
  <h1>🎆 Yakitate (焼きたて) Calorie Tracker ✨</h1>
  <p><strong>Freshly Baked (<em>appena sfornato</em>) student-first, offline Android calorie, macro &amp; micronutrient tracker for Bologna, Italy — built for UniBo students, Bologna locals, Italian bakeries &amp; regional Indian kitchens.</strong></p>

  <p>
    <a href="https://github.com/aftab234/YakitateCalorieTracker/releases/latest">
      <img src="https://img.shields.io/github/v/release/aftab234/YakitateCalorieTracker?style=for-the-badge&logo=android&logoColor=white&label=Latest%20APK&color=1E2A5A&cacheSeconds=300" alt="Latest Release" />
    </a>
    <a href="https://github.com/aftab234/YakitateCalorieTracker/releases">
      <img src="https://img.shields.io/github/downloads/aftab234/YakitateCalorieTracker/total?style=for-the-badge&logo=github&logoColor=white&label=Downloads&color=D4AF37" alt="Total Downloads" />
    </a>
    <a href="https://github.com/aftab234/YakitateCalorieTracker/actions/workflows/ci.yml">
      <img src="https://img.shields.io/github/actions/workflow/status/aftab234/YakitateCalorieTracker/ci.yml?branch=main&style=for-the-badge&logo=githubactions&logoColor=white&label=Android%20CI&color=1E2A5A" alt="Android CI" />
    </a>
    <a href="https://github.com/aftab234/YakitateCalorieTracker/actions/workflows/release.yml">
      <img src="https://img.shields.io/github/actions/workflow/status/aftab234/YakitateCalorieTracker/release.yml?style=for-the-badge&logo=gradle&logoColor=white&label=Release%20APK&color=A85428" alt="Release APK" />
    </a>
  </p>

  <p>
    <img src="https://img.shields.io/badge/Kotlin-Android-A85428?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-1E2A5A?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
    <img src="https://img.shields.io/badge/Room%20SQLite-FTS4%20Offline-1E2A5A?style=flat-square&logo=sqlite&logoColor=white" alt="Room SQLite" />
    <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-1E2A5A?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" />
    <img src="https://img.shields.io/badge/Built--in%20Foods-566-D4AF37?style=flat-square" alt="566 Built-in Foods" />
    <img src="https://img.shields.io/badge/Starter%20Recipes-29-D4AF37?style=flat-square" alt="29 Starter Recipes" />
    <img src="https://img.shields.io/badge/100%25-Offline%20First-A85428?style=flat-square" alt="Offline First" />
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-1E2A5A?style=flat-square" alt="MIT License" /></a>
  </p>

  <p>
    <a href="https://github.com/aftab234/YakitateCalorieTracker/releases/latest">
      <img src="https://img.shields.io/badge/%E2%AC%87%EF%B8%8F%20Download%20Signed%20APK-Latest%20Release-1E2A5A?style=for-the-badge" alt="Download Signed APK" />
    </a>
    <a href="CHANGELOG.md">
      <img src="https://img.shields.io/badge/%F0%9F%8E%86%20View%20Changelog-v1.13.1-D4AF37?style=for-the-badge" alt="View Changelog" />
    </a>
    <a href="ROADMAP.md">
      <img src="https://img.shields.io/badge/%F0%9F%97%BA%EF%B8%8F%20Roadmap-Upcoming%20Features-A85428?style=for-the-badge" alt="Roadmap" />
    </a>
    <a href=".github/ISSUE_TEMPLATE/food_request.md">
      <img src="https://img.shields.io/badge/%F0%9F%A5%90%20Request%20a%20Food-Bologna%20%2F%20Indian-1E2A5A?style=for-the-badge" alt="Request a Food" />
    </a>
  </p>

  <br />
  <img src="docs/assets/yakitate_anime_new_year_banner.png" alt="Yakitate Anime New Year Bakery Banner" width="860" />
</div>

---

## 🎆 Why *Yakitate*?

In Japanese, ***yakitate* (焼きたて)** means *"freshly baked"* — the exact spirit of Italian ***appena sfornato***. Designed around daily life in **Bologna** (targeted on **Redmi Note 15 Pro 5G / Dimensity 7400-Ultra**), it brings together local *trattorie*, **University of Bologna (ER.GO / Mensa UniBo)** daily menus, **Lidl *Il Forno* / Coop / In's Mercato / Cafe** bakeries, *Via Zamboni / Via Petroni* student eats, and **Odia, Bengali, Bihari, North Indian**, and **Indian-Italian** home cooking — **100% local on-device** with zero accounts, subscriptions, or cloud lock-in.

---

## ✨ Highlights

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>📸 3-Tier Food &amp; Label Scanner</h3>
      Offline ML Kit Barcode + live Open Food Facts v2 caching, Offline Bounding-Box Label OCR + Atwater energy verification (`4P + 4C + 9F`), and optional encrypted BYOK Plate Vision AI (`OpenRouter`, `Cloudflare`, `Groq`, `Gemini`) with per-provider model dropdowns &amp; capture preview.
    </td>
    <td width="50%" valign="top">
      <h3>🧂 Full Health, Sodium &amp; Vitamins</h3>
      Canonical <code>NutrientCatalog</code> tracks Sodium &harr; Salt (`× 400`), Sugars, Added Sugars, Sat/Trans/Mono/Poly Fats, Omega-3, Cholesterol, 12 Minerals, Vitamins A–K &amp; B1–B12, and Caffeine — scaled per gram logged.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>🥐 566 Built-in Foods &amp; Mensa ½+½ Tray Builder</h3>
      Room FTS4 offline search across <strong>459 curated foods</strong> (UniBo Canteens with <strong>½+½ Contorni</strong> &amp; AI Describe, Lidl / Coop / In's Bakery &amp; Cafe, Bologna street eats, regional Indian kitchens) + <strong>107 Italy/India regional reference foods</strong> + live <strong>OFF Italy / India / Global &amp; USDA</strong> search + <strong>29 homemade recipes</strong>.
    </td>
    <td width="50%" valign="top">
      <h3>☕ Beverages Slot, Coffee Counter &amp; AI Skills</h3>
      Dedicated <strong>Beverages</strong> slot, categorized <strong>32-Drink Coffee &amp; Caffeine Counter</strong> (Beans, Decaf, Orzo, Ginseng, Hot Chocolate + Sugar levels &amp; <code>400 mg</code> gauge), and <strong>18 optional Plugins</strong> (or your own <code>SKILL.md</code>) &amp; <strong>Share → Yakitate</strong> with <code>Total:</code> checksum validation.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>🗓️ Widget, Planner, Insights PDF &amp; New Year Theme</h3>
      Home-screen <strong>Android Widget</strong> (<code>+250 ml</code>, Scan, Mensa), <strong>Monthly Calendar</strong>, <strong>Pantry Meal Planner</strong> (with <strong>½+½ Veg Sides</strong>), <strong>Trends &amp; PDF Report</strong>, <strong>Hydration/Fasting</strong> (toggleable independently of water reminders), <strong>App theme switcher</strong> (<em>New Year</em> / <em>Classic Bakery</em>), &amp; <strong>6 Custom Baker Outfits</strong>.
    </td>
    <td width="50%" valign="top">
      <h3>📤 Favorites, Reminders, Calculator &amp; 100% IT/EN</h3>
      <strong>Saved Meal Presets</strong> &amp; <strong>Copy Yesterday</strong>, <strong>Local WorkManager Reminders</strong>, <strong>CSV/JSON/PDF Export</strong>, offline <strong>Target Calculator</strong>, <strong>Extrapolator</strong>, <strong>Describe AI</strong> &amp; <strong>100% Italian / English UI</strong>.
    </td>
  </tr>
</table>

---

## 🎨 Anime Bakery UI & Custom Icon Showcase

<div align="center">
  <table>
    <tr>
      <td align="center" width="38%">
        <img src="app/src/main/res/drawable-nodpi/diary_hero_banner.webp" alt="Diary Hero Banner" width="300" /><br />
        <sub><strong>Cozy Diary Hero Banner</strong></sub>
      </td>
      <td align="center" width="38%">
        <img src="app/src/main/res/drawable-nodpi/pantry_recipes_banner.webp" alt="Pantry & Recipes Banner" width="300" /><br />
        <sub><strong>Kitchen &amp; Pantry Banner</strong></sub>
      </td>
      <td align="center" width="24%">
        <img src="app/src/main/res/drawable-nodpi/mascot_scanner_plate.webp" alt="Scanner Plate Mascot" width="140" /><br />
        <sub><strong>Scanner Empty-State Mascot</strong></sub>
      </td>
    </tr>
  </table>
  <p>
    <img src="app/src/main/res/drawable-nodpi/icon_nav_diary.webp" alt="Diary Icon" width="48" />&nbsp;&nbsp;
    <img src="app/src/main/res/drawable-nodpi/icon_nav_scan.webp" alt="Scan Icon" width="48" />&nbsp;&nbsp;
    <img src="app/src/main/res/drawable-nodpi/icon_nav_pantry.webp" alt="Pantry Icon" width="48" />&nbsp;&nbsp;
    <img src="app/src/main/res/drawable-nodpi/icon_nav_settings.webp" alt="Settings Icon" width="48" />&nbsp;&nbsp;&bull;&nbsp;&nbsp;
    <img src="app/src/main/res/drawable-nodpi/icon_meal_breakfast.webp" alt="Breakfast Icon" width="48" />&nbsp;&nbsp;
    <img src="app/src/main/res/drawable-nodpi/icon_meal_lunch.webp" alt="Lunch Icon" width="48" />&nbsp;&nbsp;
    <img src="app/src/main/res/drawable-nodpi/icon_meal_dinner.webp" alt="Dinner Icon" width="48" />&nbsp;&nbsp;
    <img src="app/src/main/res/drawable-nodpi/icon_meal_snack.webp" alt="Snack Icon" width="48" />&nbsp;&nbsp;
    <img src="app/src/main/res/drawable-nodpi/icon_meal_beverages.webp" alt="Beverages Icon" width="48" />
  </p>
  <sub>Custom transparent WebP navigation &amp; meal-slot icons crafted alongside the anime mascot — including the switchable <strong>New Year</strong> theme (midnight indigo &amp; champagne gold launcher icon, banners, nav icons, and <em>New Year Celebration</em> wardrobe outfit) and <strong>Classic Bakery</strong> theme.</sub>
</div>

---

## 🧭 3-Tier Scanner & Nutrition Architecture

```mermaid
flowchart LR
    Cam["📷 CameraX / Photo Picker"] --> T1["Tier 1: ML Kit Barcode\n(EAN / UPC)"]
    Cam --> T2["Tier 2: ML Kit Text OCR\n(Row/Col 100g vs Portion)"]
    Cam --> T3["Tier 3: Optional BYOK Vision AI\n(AES-256-GCM Multi-Provider)"]

    T1 -->|"Local Hit"| DB[("🗄️ Room v8 + FTS4\nyakitate.db")]
    T1 -->|"Online Miss"| OFF["🌐 Open Food Facts v2\n(Cache Forever)"] --> DB

    T2 --> Atwater["⚖️ Atwater Validator\n+ NutrientCatalog Diff"]
    Atwater -->|"Verified Pantry Override"| DB

    T3 -->|"OpenRouter → CF → Groq → Gemini\n(429 Fallback)"| Diary["🥗 Proportional Diary Log\n+ Micronutrients & Salt"]
    DB --> Diary
```

### Detailed Health & Micronutrient Tracking
Every barcode lookup, OCR label scan, pantry item, and portion edit scales both macros **and** micronutrients, stored in the Room database (now `v8`; `unit` &amp; fixed `servingSizeGrams` added in `v8`, micronutrient columns added in `v3` via `MIGRATION_1_2`..`MIGRATION_7_8`):
- **Sodium & Salt Focus:** Bidirectional `Sodium (mg)` &harr; `Salt (g)` sync (`salt_g × 400 = sodium_mg`) + visual alert near the `2,300 mg` daily threshold.
- **Heart & Fats:** Sugars, Added Sugars, Saturated Fat, Trans Fat, Monounsaturated Fat, Polyunsaturated Fat, Omega-3, Cholesterol.
- **Electrolytes & Minerals:** Sodium, Salt, Potassium, Calcium, Iron, Magnesium, Zinc, Phosphorus, Iodine, Selenium, Copper, Manganese.
- **Vitamins & Other:** Vitamins A, C, D, E, K, B1–B12, and Caffeine — inspectable in the expandable **Sodium, Vitamins & Health** panel on the **Diary** screen (with OCR noise filtering so tokens like `B12`, `D3`, `Omega-3`, and `% DV` / `% VNR` never corrupt gram values).

---

## 🍱 Built-in Offline Foods (`566`) &amp; Homemade Recipes (`29`)

In addition to the **`459` curated foods** below, Yakitate `v1.12.0` bundles **`107` unique regional reference foods** (`55` Italian generic foods/drinks in `ml` &amp; `g` + `52` Indian IFCT/INDB millets, dals, sabzis, steamed foods, chutneys &amp; drinks), plus live **Open Food Facts (Italy / India / Global)** and **USDA FoodData Central** search in **Kitchen &amp; Pantry**.

<details>
<summary><strong>🥐 Bakery &amp; Cafe — Lidl <em>Il Forno</em>, Coop, In's Mercato &amp; Italian Cafes (55 Items)</strong></summary>

Filterable in **Kitchen & Pantry** with the `Bakery & Cafe` chip and its 3 sub-chips (`All Bakery`, `Breads & Rolls`, `Savory Forno & Bar`, `Sweet Pastries & Cafe`):
- **Breads & Rolls (`14`):** *Baguette / Filone Rustico*, *Ciabatta Italiana*, *Rosetta / Michetta*, *Panino all'Olio / Tartaruga*, *Panino ai Cereali e Semi*, *Panino ai Semi di Zucca (Lidl)*, *Pane Casereccio / Pugliese*, *Pane di Segale / 5 Cereali*, *Brezel / Pretzel Salato (Lidl)*, *Laugenstange / Brezel al Formaggio (Lidl)*, *Pan Bauletto Bianco & Integrale*, *Grissini Torinesi*, and *Taralli Pugliesi*.
- **Savory Forno & Bar (`12`):** *Pizzetta Sfoglia al Pomodoro*, *Pizzetta Margherita da Banco*, *Focaccia Bianca al Rosmarino*, *Focaccia con Pomodorini e Olive*, *Fagottino / Rustico Würstel*, *Sfoglia Spinaci e Ricotta*, *Sfoglia Prosciutto e Formaggio*, *Calzone al Forno*, *Panzerotto Fritto*, *Schiacciata Romana*, *Toast Classico Prosciutto e Formaggio*, and *Panino Caprese*.
- **Sweet Pastries & Cafe (`29`):** *Cornetto / Brioche Integrale al Miele*, *Cornetto / Brioche all'Albicocca*, *Cornetto / Brioche Vegana ai Frutti di Bosco*, *Pain au Chocolat / Saccottino*, *Girella all'Uvetta*, *Treccia Noci Pecan e Acero (Lidl)*, *Sfoglia alla Mela / Strudel*, *Ventaglio / Prussiana*, *Bombolone / Krapfen (Crema & Cioccolato)*, *Ciambella Fritta*, *Donut Glassato*, *Muffin (Cioccolato & Mirtilli)*, *Cookie*, *Brownie*, *Cinnamon Roll*, *Pastel de Nata (Lidl)*, *Sfogliatella*, *Cannolo Siciliano*, *Crostata (Marmellata & Nutella)*, *Torta della Nonna*, *Torta di Mele*, *Tiramisù Monoporzione*, *Bignè alla Crema*, *Plumcake allo Yogurt*, *Biscotti Frollini / Cantucci*, and *Raviola Bolognese*.

</details>

<details>
<summary><strong>🍽️ Bologna University Canteens — Mensa UniBo / ER.GO (83 Items + Tray Builder)</strong></summary>

Categorized cleanly in **Kitchen & Pantry** via the `UniBo Canteens` chip and course sub-filters (`All Mensa`, `Primi Piatti`, `Secondi Piatti`, `Contorni`, `Pane & Extra`):
- **Primi Piatti (`23`):** *Spaghetti aglio, olio e peperoncino*, *Ravioli di magro pasticciati*, *Mezzi rigatoni all'amatriciana*, *Risotto funghi e piselli*, *Penne pesto di radicchio rosso, ricotta e pomodori secchi*, *Risotto speck e funghi*, *Farfalle con broccoli*, *Rigatoni alla pancetta*, *Sedani, zucchine e mandorle tostate*, *Gnocchetti sardi prosciutto e formaggio*, *Farfalle alle cozze / vongole*, *Risotto alla milanese*, *Orecchiette con cime di rapa e pancetta*, *Penne al ragù di lenticchie*, *Maccheroni zucca e salsiccia*, *Farrotto radicchio e asiago*, *Maccheroni manzo e carciofi*, *Cannelloni ricotta e spinaci*, *Raviolini di magro burro e salvia*, *Fusilli cavolfiore, prosciutto e mandorle*, *Mezzi rigatoni prosciutto e noci*, *Gnocchi alla sorrentina*, and *Penne alle vongole*.
- **Secondi Piatti (`30`):** Vegetarian bakes & mains (*Sformato legumi e cereali*, *Sformato di spinaci e patate*, *Sformato di zucchine*, *Sformato di zola e zucca*, *Gâteau di ceci con zucca*, *Sfogliata vegetariana*, *Feta al forno con olive nere*, *Frittata di peperoni e scamorza*, *Frittata di cipolle*, *Hamburger vegetariano di legumi e formaggi*, *Hamburger vegetariano di verdure e funghi*, *Falafel di ceci*, *Polpette di verdure*), fish (*Impanata di pesce*, *Merluzzo in crosta*, *Filetto di trota alla mugnaia*, *Filetto di persico impanato*), and meat/grill (*Hamburger di manzo alla griglia*, *Salsiccia in umido*, *Arrosto di vitello / tacchino alle erbe*, *Porchetta / Maiale alla griglia*, *Spiedini di carne tacchino e suino*, *Bocconcini di pollo alle erbe e pomodoro*, *Carne mista con funghi e zucca*, *Spezzatino di tacchino, curcuma e peperoni*, *Spezzatino di manzo con funghi*, *Sovracosce di pollo alla paprika*, *Lonza mele e cipolle*, *Arrosto di lonza con crema di zucca*, *Lonza al latte*).
- **Contorni (`26`):** *Carote brasate / al vapore*, *Carote al sesamo*, *Fagiolini cotti con olio d'oliva*, *Fagiolini e patate lessi*, *Broccoli al vapore / gratinati / con acciughe*, *Broccoli e cavolfiore*, *Cavolfiore arrosto*, *Cavolini di Bruxelles*, *Bieta coste al vapore / al burro*, *Misto legumi (fagioli, ceci e mais)*, *Caponata di verdure*, *Zucca arrosto al timo*, *Zucca e patate*, *Verza stufata*, *Finocchi all'olio*, *Radicchio stufato / grigliato*, *Melanzane all'olio*, *Rape rosse con olio*, *Piselli brasati / con pancetta*, *Insalata saltata*, *Patate arrosto al rosmarino*, *Patatine fritte*, and *Insalatona Mensa*.
- **Pane & Extra (`4`):** *Pane integrale*, *Pane bianco*, and organic *Yogurt intero biologico Vipiteno* (*bianco* & *alla frutta*).
- **Home-Page Mensa Tray Builder:** Compose custom **Menu Completo**, **Ridotto Primo**, or **Ridotto Secondo** trays with full portions (including full `60 g` bread rolls) directly from **Diary** or the **UniBo Canteens** filter.

</details>

<details>
<summary><strong>🍝 Bologna Local, Drinks, Kebab, Greek &amp; Asian Student Eats (94 Items + 6 Combos)</strong></summary>

Filterable via `Bologna`, `Drinks`, `Kebab / Lebanese`, `Greek`, and `Chinese / Asian`:
- **Traditional Bolognese & Italian Bars (`26`):** *Tortellini in Brodo*, *Tortellini alla Panna*, *Tagliatelle al Ragù Bolognese*, *Lasagne Verdi alla Bolognese*, *Gramigna alla Salsiccia*, *Tortelloni Ricotta e Spinaci*, *Passatelli in Brodo*, *Cotoletta alla Bolognese*, *Tigella / Crescentina* (plain & *Mortadella e Squacquerone*), *Crescentina Fritta / Gnocco Fritto*, *Mortadella Bologna IGP*, *Squacquerone di Romagna DOP*, *Piadina*, *Pizza al Taglio*, *Panino con Mortadella*, *Tramezzino*, *Focaccia Farcita*, *Cornetto / Brioche* (*Crema / Cioccolato*, *Pistacchio*), *Torta di Riso Bolognese*, and *Gelato Artigianale*.
- **Drinks — Chinese Tea Shops, Coffee & Aperitivo (`20`):** *Matcha Latte* (whole milk & oat/soy), *Brown Sugar / Taro / Oolong / Fruit / Matcha Cheese-Foam Bubble Tea*, *Yakult Green Tea*, *Caffè Macchiato*, *Caffè Americano*, *Latte Macchiato*, *Oat Cappuccino*, *Marocchino / Ginseng*, *Spremuta d'Arancia*, *Aperol / Campari / Hugo Spritz*, *Pignoletto / Lambrusco Emilia*, *Birra Media*, and *Ayran*.
- **Turkish & Lebanese Street Food (`18`):** *Turkish Döner Kebab Panino*, *Dürüm / Piadina Kebab*, *Kebab Box*, *Adana Kebab*, *Iskender Kebab*, *Chicken / Beef Shawarma Wrap*, *Falafel Wrap* & *Crispy Falafel*, *Hummus*, *Baba Ghanoush*, *Tabbouleh*, *Fattoush*, *Kibbeh*, *Lahmacun*, *Arabic Pita*, *Baklava*, and *Lebanese Mint Tea*.
- **Greek Tavernas (`10`):** *Greek Pita Gyros*, *Chicken & Pork Souvlaki*, *Gyros Plate*, *Tzatziki*, *Moussaka*, *Spanakopita*, *Horiatiki Salad*, *Feta DOP*, and *Grilled Halloumi*.
- **Chinese Street Food, Ramen, Sushi & Poke (`20`):** *Pork & Veggie Bao*, *Rogamo / Roujiamo*, *Jiaozi*, *Crystal Dim Sum*, *Wontons in Chili Sauce*, *Jianbing*, *Chow Mein*, *Riso alla Cantonese*, *Mapo Tofu*, *Pollo alle Mandorle*, *Tonkotsu & Shoyu/Miso Ramen*, *Poke Bowls*, *Salmon Nigiri*, *Uramaki*, *Onigiri*, and *Kimbap*.
- **`6` Bologna Starter Recipes:** *Bologna Aperitivo & Tigelle Plate*, *UniBo Student Salmon Poke Bowl*, *Lebanese Falafel, Hummus & Tabbouleh Plate*, *Greek Chicken Souvlaki Meal*, *Bologna Bar Breakfast*, and *Chinese Shop Matcha Latte & Bao Snack*.

</details>

<details>
<summary><strong>🍛 Indian Regional, Indian-Italian Fusion &amp; Whole Foods (215 Items + 23 Starter Recipes)</strong></summary>

Filterable with `Odia`, `Bengali`, `Bihari`, `North Indian`, `Indian`, `Indian-Italian`, and `Italian / Whole` chips:
- **Odia (`21`):** *Chitou Pitha*, *Saru / Budha Chakuli Pitha*, *Enduri / Manda / Arisa / Kakara / Poda Pitha*, *Odia Dalma*, *Pakhala / Dahi Pakhala*, *Saga Bhaja*, *Santula*, *Aloo Bharta*, *Badi Chura*, *Besara*, *Macha Besara*, *Chingudi Tarkari*, *Mudhi Mansa*, *Chhena Poda*, *Rasabali*.
- **Bengali (`18`):** *Luchi*, *Aloor Torkari*, *Beguni*, *Aloo Posto*, *Shukto*, *Cholar Dal*, *Mochar Ghonto*, *Dhokar Dalna*, *Macher Jhol*, *Shorshe Ilish*, *Chingri Malai Curry*, *Kosha Mangsho*, *Dim Kosha*, *Bhuna Khichuri*, *Kolkata Egg Roll*, *Jhal Muri*, *Mishti Doi*, *Rosogolla / Sandesh*.
- **Bihari (`16`):** *Litti*, *Aloo Baingan Chokha*, *Sattu Paratha*, *Sattu Sharbat*, *Ghugni*, *Dal Pitha*, *Chura Dahi*, *Kadhi Bari*, *Chana Dal Tadka*, *Kala Chana Ghugni*, *Champaran Mutton Handi*, *Bihari Chicken Bhuna*, *Aloo Bhujia Sabzi*, *Tisi / Alsi Chutney*, *Dhuska*, *Thekua*.
- **North Indian & Indian (`72`):** *Besan Chilla*, *Moong Dal Chilla*, *Suji / Oats / Paneer-Stuffed Chilla*, *Poha*, *Veg Daliya*, *Soya Keema Matar*, *Palak & Kadai Paneer*, *Tandoori Chicken*, *Chicken Tikka*, *Aloo Jeera / Matar*, *Gobi / Paneer / Aloo Paratha*, *Chole Bhature*, *Idli*, *Dosa*, *Sambar*, *Biryani*, *Dal Tadka / Makhani*, *Rajma*, *Masala Chai*, etc.
- **Indian-Italian & Supermarket Staples (`88`):** *Conad / Esselunga* staples (*Parmigiano Reggiano DOP*, *Mozzarella*, *Ricotta*, *Bresaola*, *Olio EVO*, *Passata*), *Italian-Spiced Paneer & Lentil Bolognese*, *Palak Ricotta Penne*, *Desi Masala Chicken Pasta*, plus *Primo Sale / Fiocchi di Latte* paneer swaps across **29 multi-serving starter recipes**.

</details>

---

## 🗺️ What's New in `v1.13.1` &amp; Upcoming Roadmap

See [**`ROADMAP.md`**](ROADMAP.md) for the full feature breakdown:

| Area | Status in `v1.13.1` |
|---|---|
| **`v1.13.1` Fixes** | ✅ **Accurate Next Meal AI &amp; `SKILL.md` Prompts** — replaced fake example numbers in the Yakitate output template with placeholders (`NOT what I ate`), added explicit `kcal` units to logged dishes (and overflow sums), fixed over-target messaging (`ALREADY OVER TARGET by X kcal (0 kcal left)` + `eaten/target` macros + skip/light advice), kept only the primary meal in the summary block, synced `DayContext` with effective `Your limits` + water toggle, reset `Copied!` button on edits, and showed `+X over` on the Meal Planner chip |
| **`v1.13.0` Features** | ✅ **🇮🇹 Italy-Default, Modifiable Meal Times** (`08:00` / `13:00` / `17:00` / `20:30` / `10:30`, windows `11:30` / `15:30` / `19:30`, editable under **Settings → Meal times** with reset) • **⚖️ Gram/ml &amp; Portion Scaling in Copy Dialog** (synced portions ↔ amount + fraction chips for single items; scale multiplier for groups/whole meals) • **✨ Next Meal AI** (API key or short copy-pastable Gemini prompt with **Italian / Indian / Either** cuisine selector and 1-tap logging) |
| **`v1.12.2` Fix** | ✅ **4-Tier Limit Priority (`Your limits > Daily target > Imported file > Catalog plugin`)** — setting a nutrient in **Your limits** now always overrides an imported `SKILL.md` file (Option A: if you set only a calorie `max` above your daily weight-goal target, that daily target becomes `min`; if you leave `Calories` out of **Your limits**, your imported file's calorie rule applies as written) |
| **`v1.12.1` Fixes** | ✅ **🎯 Personal Calorie &amp; Macro Limits Sync with Home &amp; Widget** (limits in **Your limits** now drive the Home gauge, macro tiles, hydration card, Baker Companion, Meal Planner, Calendar, Insights &amp; Widget, plus `% of calories` limits) • **Weight-Goal Daily Target as Minimum** (setting a calorie `max` above your daily weight-goal target automatically uses that target as `min` with a gauge tick mark; setting a lower `max` works cleanly with no conflict) |
| **`v1.12.0` Features &amp; Fixes** | ✅ **🎆 New Year Theme &amp; Icon Pack** (launcher icon, nav icons, hero/pantry banners, `New Year / Classic Bakery` switcher &amp; `New Year Celebration` outfit) • **📏 `ml` / `g` Units Everywhere** • **✨ Estimate Missing Sugars, Sat. Fat &amp; Sodium** (respects unknown `?` vs explicit `0`) • **☕ Auto-Detect Caffeine** (scans, pasted AI, EU label notices + manual 1-tap add in Edit Log) • **🌍 More Food Databases (Option C)** (live OFF Italy/India/Global + USDA search with EU carb conversion, `107` bundled IT/IN foods, upgraded `build_offline_food_db.py`) • **🍽️ Group Pasted/Shared AI Meals** • **💧 Water Tracking Toggle** (independent reminders) • **⚖️ Fixed Base Portions** in Edit Log |
| **`v1.11.2` Fixes** | ✅ **🍽️ Only the dishes from an AI's reply** — notes and menu advice are no longer logged as food, and the preview names what it left out • **Longer AI Skills answers** |
| **`v1.11.1` Fixes** | ✅ **📋 Paste meals from another AI** — clearer steps for adding Yakitate's format to your Gemini, ChatGPT or Claude `SKILL.md`, with Import SKILL.md back on that card • **Thousands separators** in pasted replies ("1,240 kcal") are read correctly, and a total line in backticks is no longer logged as a dish |
| **`v1.11.0` Features &amp; Fixes** | ✅ **🧩 Plugins** — 18 optional ones in Settings (lower salt, halal, vegan, Ramadan meals, more fibre…), several at once with the stricter limit winning, plus your own from a file • **📏 Daily limits** for any nutrient • **❔ Unknown instead of 0** for sugars, saturated fat and sodium nobody has read, with "at least" totals • **⚠️ Food warnings** for pork, alcohol, meat and the 14 EU allergens (not an allergy check) • **🔔 Your own reminders** • **🙈 Hide calories and macros**, or turn off the fasting timer |
| **`v1.10.7` Fix** | ✅ **No Google cloud backup of your diary** — Android's automatic backup no longer copies app data to your Google account; moving directly to a new phone (Android 12+) still works |
| **`v1.10.6` Features &amp; Fixes** | ✅ **✏️ Rename foods, recipes and diary entries** — a pencil in Kitchen &amp; Pantry and a Name field in Edit Log, with a checkbox to rename every logged entry too • **Sturdier AI replies** — malformed JSON is repaired and complete items kept; a temporary 503 is retried once • **Plain-words AI errors** with Show details |
| **`v1.10.5` Features &amp; Fixes** | ✅ **✨ Inaccurate? Read with AI** — read a label photo with your own AI provider (1 request), with differences from offline OCR listed and an optional "Always read labels with AI" • **Small decimals in label OCR** — "0,7" no longer becomes 7 when the zero is read as O, the zero or comma is missed, or the number is split at the comma • **Anonymous active-user count** (`daily=1` / `monthly=1`, no ID, can be turned off) |
| **`v1.10.4` Features &amp; Fixes** | ✅ **Re-verify Label via OCR** from Edit Log for packaged foods, updating that Diary entry in place (Half-way check now only on AI-estimated entries; Quick Log's OCR button moved up) • **Lost decimal commas** in label OCR ("39" for "3,9") fixed when impossible as read, with full-quality label photos • **Sodium units:** 43.6 mg no longer becomes 43600 mg (Open Food Facts mg values, OCR "mg" read as "g", AI mg in grams fields) • **Unit range checks** for misread label bases ("per 10 g"), vitamins ("µg" read as "mg") and Open Food Facts per-serving values |
| **`v1.10.3` Features &amp; Fixes** | ✅ **🔍 Half-Way Accuracy Check** — photograph a half-eaten dish so the AI sees inside (fillings, layers, sauce, oil), then average with or replace the first estimate, from a highlighted 🔍 chip on today's AI-estimated Diary cards (also in Edit Log and the group ⋮ menu), with hidden ingredients and a 1-AI-request warning • **Decimal commas** ("82,5 g", "1,5 pizze") stay one food in Quick Add, voice and Plate AI notes • **Copy whole meals** from each meal header via Copy to… |
| **`v1.10.2` Feature** | ✅ **Copy to Any Day, Meal &amp; Time** — the copy button on an entry or a grouped AI meal opens a pre-filled Copy to… dialog (Today, original meal, that meal's default time) to copy to tomorrow, any day or another meal, with correct times sent to Health Connect |
| **`v1.10.1` Features** | ✅ **Date &amp; Time on Every Log** — pre-filled one-tap 📅 date · 🕒 time row in every logging dialog (Scanner, Plate / Describe AI, Quick Log, Mensa, Recipes, Presets, Coffee, Copy Previous Food…), amber "Logging to Thu 17 Dec" when not today, meal-appropriate default times for backfilled meals, date moving in Edit Log, and real meal times sent to Health Connect • **Move to Another Meal** (Edit Log meal picker + Move to… for whole AI meal groups) • **24h / AM-PM Time Format** (Automatic, 24-hour or 12-hour) |
| **`v1.10.0` Features &amp; Fixes** | ✅ **Grouped AI Meals** (`Room v6`, `MIGRATION_5_6`: Plate AI &amp; Describe AI logged as one expandable meal card with Copy Group / Delete Group) • **Burn &amp; Step Goals** (WHO / ACSM-based, "X kcal left to burn" in Diary &amp; Insights) • **Fractional Portions ↔ Grams** (`1/2`, `1 1/2`, `½`, `0.75`) • **`HH:mm` Log Times** on every entry + editable time • **Automatic Default Servings** (OFF multipacks &amp; single-serve packs, OCR pack weight &amp; 2-column ratio) • **Fixes:** Label OCR buttons &amp; wrong-value regression, nested &amp; reasoning-model AI replies, sugars &amp; saturated fat in Plate / Describe AI |
| **`v1.9.0` New Features** | ✅ **Photo + Word Description Plate AI &amp; Dual-Source Cross-Check** (1-call combined Photo + Text/Voice note OR optional separate 2-call AI check, plus automatic offline cross-check against Local Pantry &amp; Previously Eaten history with `Photo/AI`, `2nd Source`, and `Average` actions) • **Ingredient → Dish Guesser (`DishInferenceEngine`)** integrated inside **Plate AI Results** (turns fragmented ingredients like *lentils + pumpkin + potato* into curated *Odia Dalma*) and **Label OCR → Guess Dish** (32 regional Indian/Italian signatures + custom recipes + optional BYOK AI guess) |
| **`v1.8.3` Fixes &amp; Features** | ✅ **Per-Serving (`per XX g/ml`) Auto-Normalization** across Offline Label OCR, Online Open Food Facts Barcodes (including per-serving-only &amp; duplicated-100g OFF entries), and Custom **`Values are per (g/ml)`** input in Label Verify &amp; New Food dialogs • **Copy Previous Food** picker + 1-tap **Copy to Today** on Diary food cards |
| **`v1.8.2` Fix** | ✅ **Verify via OCR Opens Live Camera First** — tapping **Verify via OCR** from a barcode scan or Pantry now opens the live **Label OCR** camera with a product instruction banner (`Capture Label` or `Manual` override) before showing the side-by-side comparison sheet |
| **`v1.8.1` Fixes** | ✅ **Calorie Gauge `+<burned> 🔥` Indicator** • **Companion &amp; Home Widget Aligned with Burned Exercise Target** • **Fiber Goal Progress Bar on Diary** • **Custom Fasting Goal Chip (`8–36h`) Alongside `14h / 16h / 18h`** |
| **`v1.8.0` New Features** | ✅ **Two-Way Google Health Connect** (`connect-client:1.1.0`, 100% local on-device: reads Steps, Active Calories, Workouts &amp; Weight; optional writes for Meals incl. caffeine/sodium, Water, Weight &amp; Workouts; opt-in **"Add burned exercise calories to daily target"**) • **Unified Activity &amp; Workouts** (`Room v5`, `MIGRATION_4_5` + legacy import migration, Diary **Activity &amp; Workouts** card &amp; **Insights → Activity** tab) • **Full JSON Backup `v2` &amp; Restore (`.json`)** in Settings |
| **`v1.7.0` Features** | ✅ **Half &amp; Half (`½ + ½`) Contorni &amp; Veg Sides** (Mensa Builder + Pantry Planner) • **Dedicated `Beverages` (`Bevande`) Slot &amp; Anime Icon** • **Categorized Coffee &amp; Caffeine Counter** (32 vending drinks incl. **Ginseng**, Sugar kcal &amp; `400 mg` gauge) • **Describe AI ↔ Mensa Tray** (`Log as Mensa Tray` + BYOK text tray matching) • **Dual-Mode `SKILL.md` Runner &amp; External AI `Share → Yakitate` Bridge** (with `Total:` checksum check) • **100% Italian Localization** (Settings + Pantry) |
| **`v1.6.2` Features** | ✅ **Culturally Coherent Italian &amp; Indian Meal Planner** • **Slot-Aware `Today Left`** • **Persisted `Include Indian dishes` &amp; Exclusions** • **4-Schema Multi-CSV Importer** • **Custom Mascot Name** • **459 Curated Foods** |
| **`v1.6.1` Features** | ✅ **Breakfast Planner** (*Cappuccino / Cornetto / Brioche / Besan Chilla*) • **Opt-in Voiced Anime Baker &amp; Celebration Screens** • **Streak Freezes (`❄️`) &amp; 7-Day Flame Strip** • **Evening Save-Your-Streak Nudge (`20:30`)** • **Meal Planner Role Fix** • **Wardrobe &amp; Narrow-Dialog Wrap Polish** |
| **`v1.6.0` Features** | ✅ **Home-Screen Widget** • **WorkManager Reminders** • **Saved Favorites &amp; Copy Yesterday** • **Pantry Meal Planner** • **Auto-Guess Mensa Tray (AI + Offline)** • **Top Contributors &amp; PDF Report** • **Custom Wardrobe Avatars** |
| **`v1.5.0` Core Upgrades** | ✅ **Target Calorie &amp; Nutrient Calculator** • **Home-Page Mensa Tray Builder** • **Reuse Previously Eaten** • **Missing Nutrient Extrapolator** • **Full Italian / English UI** |
| **Export & Calendar** | ✅ **CSV / JSON / PDF Export** • **Monthly Calendar View &amp; Streak Heatmap** |
| **Companion & Habits** | ✅ **Baker Companion Card, Voiced Cheers &amp; 5 Custom Art Outfits** • **Hydration (`ml`) Tracker** • **Intermittent Fasting Timer** |
| **Insights & Smart Log** | ✅ **Weight Trend Chart** • **7d/30d Trends &amp; Contributors** • **Voice / Sentence Log** • **Recipe URL Importer** • **Auto Update Check** |

---

## 🛠️ Tech Stack & Project Structure

```text
YakitateCalorieTracker/
├── app/src/main/
│   ├── assets/
│   │   ├── curated_foods.json              # 459 curated Bologna, Mensa UniBo, Bakery, Indian & fusion foods
│   │   ├── regional_reference_foods.json   # 107 unique Italy (55) & India IFCT/INDB (52) generic foods & drinks
│   │   ├── plugins/                        # 18 optional plugins (text only, EN/IT)
│   │   └── curated_recipes.json            # 29 multi-serving regional, Bologna & fusion starter recipes
│   ├── java/com/aftab234/yakitate/
│   │   ├── data/db/                        # Room v8 (MIGRATION_1_2..7_8), FTS4 search, presets, workouts & wellness DAOs
│   │   ├── data/exporter/                  # RFC-4180 CSV, full JSON v2 backup/restore & A4 PDF nutrition report
│   │   ├── data/health/                    # Two-way on-device Google Health Connect bridge & permissions
│   │   ├── data/importer/                  # RFC-4180 External CSV parser & deduplicating importer
│   │   ├── data/remote/                    # Open Food Facts (IT/IN/Global), USDA FoodData Central, Recipe URL importer & updates
│   │   ├── data/security/                  # AndroidKeyStore AES-256-GCM encrypted BYOK store
│   │   ├── data/vision/                    # Multi-provider Vision AI client (OpenRouter/Cloudflare/Groq/Gemini)
│   │   ├── domain/nutrition/               # MeasurementUnit, NutrientCatalog, NutrientExtrapolator & TargetCalculator
│   │   ├── domain/ocr/                     # Row/column OCR parser, Atwater validator & DB diff engine
│   │   ├── domain/wellness/                # Baker Companion, CaffeineEstimator, Meal Planner, plugins & sentence parser
│   │   ├── work/                           # Offline WorkManager smart meal, hydration & fasting reminders
│   │   └── ui/                             # Jetpack Compose M3 screens, New Year/Classic themes, widget & EN/IT i18n
│   └── res/                                # Adaptive + mipmap New Year mascot launcher, WebP UI icons & raw/ OGG voice cheers
├── docs/assets/
│   ├── yakitate_anime_new_year_banner.png  # 1280×640 anime New Year hero & GitHub Social Preview banner
│   └── mascot_new_year_avatar.png          # 512×512 New Year baker-girl sticker badge
├── ROADMAP.md                              # Shipped milestones & upcoming roadmap
├── scripts/
│   └── build_offline_food_db.py            # Slim Italy OFF + USDA SQLite bundle builder
└── .github/
    ├── ISSUE_TEMPLATE/                     # Bug report & Bologna/Bakery/Indian food request templates
    └── workflows/                          # Android CI & signed Release APK (Obtainium-compatible)
```

---

## 🚀 Local Build & Testing

Requires **JDK 21** and **Android SDK (API 36)**:

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
export ANDROID_HOME=~/Library/Android/sdk

# Run all JUnit unit tests (258/258)
./gradlew testDebugUnitTest

# Build Debug & Release APKs
./gradlew assembleDebug assembleRelease

# Optional: build a sample offline SQLite DB bundle (566 foods: 459 curated + 107 regional)
python3 scripts/build_offline_food_db.py --sample-only --output /tmp/yakitate_sample.db
```

APK outputs:
- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Unsigned Release (R8 minified): `app/build/outputs/apk/release/app-release-unsigned.apk`

---

## 📦 Installation & Updates

1. **Direct APK:** Download and install the latest signed `Yakitate-v*.apk` from [GitHub Releases](https://github.com/aftab234/YakitateCalorieTracker/releases/latest).
2. **In-App Updates:** Yakitate automatically checks for new releases on startup (and manually under **Settings → App Version & Updates**).
3. **Obtainium (Optional):** Add `https://github.com/aftab234/YakitateCalorieTracker` in **Obtainium** for one-tap APK updates.

---

## 🔒 Privacy & Credentials
- All food logs, custom pantry items, recipes, and cached barcodes stay **100% locally on-device** in Room SQLite (`yakitate.db`). Since `v1.10.7` nothing is included in Android's Google cloud backup either; moving directly from an old phone to a new one (Android 12+) still copies it.
- No ads, accounts, or user-data servers. The only background request is the release check against `https://anunfatediteration.me/yakitate_version.json`. Its first check of each UTC day adds `daily=1` (and of each UTC month `monthly=1`) so active users can be counted: no ID, no device data, nothing from your diary. Turn it off in **Settings → App version & updates**.
- **Settings → Plugins → Check for new plugins** downloads the whole plugin list from the same site, only when you tap it. The request doesn't say which plugins you use.
- When you ask a question under **AI Skills**, the text of your active plugins goes to your own AI provider. Today's totals, your limits and the foods you avoid are added only if you tick **Include my day**. A JSON backup asks before including plugins.
- Optional Plate AI BYOK keys are encrypted on-device with **AndroidKeyStore (`AES-256-GCM`)** and never stored in GitHub.

---

## 🗂️ Open Food Database Attributions
- **Open Food Facts** (Italy, India &amp; Global) — licensed under **ODbL 1.0** (`https://world.openfoodfacts.org`).
- **USDA FoodData Central** — **CC0 1.0** public domain (`https://fdc.nal.usda.gov`); US total carbohydrate values are converted to EU available carbs (`max(0, total carbs − fiber)`).
- **IFCT 2017** (National Institute of Nutrition, India) &amp; **INDB / Anuvaad** — regional Indian composition reference values.
- **Swiss FSVO Food Composition Database** (native Italian names) &amp; **ANSES CIQUAL** — supported by `scripts/build_offline_food_db.py` for custom offline SQLite bundles.

---

## ⚕️ Health Disclaimer (EU)
- Yakitate is a general food-logging and wellness app. It is **not intended to diagnose, prevent, monitor, predict, treat or alleviate any disease, injury or disability**, and is not offered as a medical device under [Regulation (EU) 2017/745 (MDR)](https://eur-lex.europa.eu/eli/reg/2017/745/oj). It has no CE marking and has not been assessed by any health authority.
- Nutrition values, calorie targets, label scans and AI estimates can be wrong, and the sugars, saturated fat and sodium of the built-in foods are estimates. **Don't use them to work out a dose of insulin or any other medicine**, or to decide whether a food is safe for an allergy or coeliac disease (a missing warning doesn't mean it is): check the packaging or ask whoever made the food.
- Nothing in the app, its AI answers, plugins or imported `SKILL.md` files is medical advice. A plugin's note on a type of medicine is general information, not a check of the medicines you take. If you have a health condition, take medicines, are pregnant, or have or have had an eating disorder, talk to a doctor, dietitian or pharmacist before changing how you eat.
