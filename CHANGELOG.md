# 🎄 Changelog — Yakitate (焼きたて) Calorie Tracker

All notable releases of **Yakitate (`com.aftab234.yakitate`)**.

---

## `v1.4.0` — In-App Update Checker & Future Features Roadmap
- **In-App Update Checker (`anunfatediteration.me` Cloudflare Worker Backend):**
  - Added `AppUpdateChecker` polling `https://anunfatediteration.me/yakitate_version.json` silently on launch (5s timeout, zero offline popups) and manually from **Settings → App Version & Updates**, with direct signed APK download, changelog preview, and *"Skip vX"* persistence.
  - Backed by a Cloudflare Worker edge proxy that caches GitHub's latest release metadata (`yakitate_version.json` static fallback + live GitHub Releases sync).
- **Future Features Roadmap ([ROADMAP.md](ROADMAP.md)):**
  - Documented upcoming local-first milestones: **CSV/JSON Export**, **Monthly Calendar View & Streak Heatmap**, **Interactive Anime Baker Companion & Outfits**, **Hydration Tracker**, **Intermittent Fasting Timer**, **Weight Progress Trend Graph**, **Pattern Insights & Meal Balance Score**, **Voice Logging**, **Recipe URL Importer**, **Local Reminders**, and **Glance Widgets**.

---

## `v1.3.0` — Bakery & Cafe Expansion + Mensa Bread Fix
- **Bakery & Cafe Catalog (`+55` items → `447` curated foods total):**
  - Added everyday **Lidl (*Il Forno*), Coop, In's Mercato, and Italian cafe / pasticceria** items split into `Bakery • Breads & Rolls` (`14`), `Bakery • Savory Forno & Bar` (`12`), and `Bakery • Sweet Pastries & Cafe` (`29`) — including *Brezel*, *Laugenstange*, *Treccia Noci Pecan e Acero*, *Pastel de Nata*, *Pain au Chocolat*, *Bombolone / Krapfen*, *Sfogliatella*, *Cannolo Siciliano*, and *Raviola Bolognese*.
- **Kitchen & Pantry UI:** Added **`Bakery & Cafe`** cuisine chip plus contextual course sub-chips (**`All Bakery`**, **`Breads & Rolls`**, **`Savory Forno & Bar`**, **`Sweet Pastries & Cafe`**).
- **Mensa UniBo Naming Cleanup:** Renamed `"Pane integrale in panino (Mensa UniBo)"` → `"Pane integrale (Mensa UniBo)"` and `"Pane bianco in panino (Mensa UniBo)"` → `"Pane bianco (Mensa UniBo)"` with automatic in-place Room database migration for existing installs.

---

## `v1.2.0` — Bologna University Canteens (Mensa UniBo / ER.GO) + CI Release Fix
- **UniBo Canteen Menu (`+83` items + `5` Meal Combos → `392` curated foods / `34` recipes):**
  - Categorized across **`Primi Piatti` (`23`)**, **`Secondi Piatti` (`30`)**, **`Contorni` (`26`)**, and **`Pane & Extra` (`4`)**, plus `5` balanced Mensa tray combos (*Ridotto Secondo* & *Menu Completo*).
- **Kitchen & Pantry UI:** Added **`UniBo Canteens`** chip with contextual course sub-filters (**`All Mensa`**, **`Primi Piatti`**, **`Secondi Piatti`**, **`Contorni`**, **`Pane & Extra`**).
- **Release CI Fix:** Added Google's Maven Central mirror in `settings.gradle.kts`, disabled blocking release lint builds (`lint.checkReleaseBuilds = false`), and hardened keystore decoding in `.github/workflows/release.yml` for reliable signed GitHub Release APKs.

---

## `v1.1.0` — Bologna Local & Student Expansion + Anime UI + Full Health Nutrients *(bundled into `v1.2.0` release)*
- **Bologna Local & Student Food/Drink Expansion (`+94` items + `6` starter recipes):**
  - Traditional Bolognese dishes (*Tortellini*, *Tagliatelle al Ragù*, *Tigella*, *Piadina*, *Cotoletta*), Chinese tea-shop *Matcha* & *Bubble Tea*, bar espresso/spritz drinks, Turkish kebab, Lebanese shawarma/falafel, Greek gyros/souvlaki, bao, ramen, and poke bowls.
- **Anime Bakery UI & Mascot Icon Pack:** Warm *freshly-baked* Material 3 light/dark palette, anime baker-girl mascot launcher icon across adaptive/legacy densities, custom WebP nav & meal slot icons, animated calorie arc gauge, and bakery hero banners.
- **Comprehensive Health & Micronutrient Tracking (`Room v2` / `MIGRATION_1_2`):**
  - Added canonical `NutrientCatalog` covering Sodium <-> Salt bidirectional sync (`salt_g × 400 = sodium_mg`), Sugars, Added Sugars, Sat/Trans/Mono/Poly Fats, Omega-3, Cholesterol, Electrolytes & Minerals, Vitamins A/C/D/E/K & B1–B12, and Caffeine — with proportional scaling on Diary log edits.
- **External Import Naming Cleanup:** Genericized importer labels to **External Import** / **External CSV** while maintaining full RFC-4180 CSV deduplication.

---

## `v1.0.0` — Initial Release
- **3-Tier Offline-First Scanner:**
  1. CameraX + bundled ML Kit Barcode Scanner with local Room + FTS4 lookup and live Open Food Facts v2 caching.
  2. Offline ML Kit Text Recognition v2 row/column parser + Atwater energy validator (`4P + 4C + 9F`) + Verified Pantry diff sheet.
  3. Optional encrypted BYOK Plate Vision AI (`AndroidKeyStore AES-256-GCM`) across OpenRouter `:free`, Cloudflare Workers AI, Groq, and Google Gemini.
- **Regional Indian & Indian-Italian Kitchens (`215` curated foods + `23` starter recipes):** Odia, Bengali, Bihari, North Indian, and Indian-Italian supermarket swaps (*Primo Sale*, *Ricotta*, *Fiocchi di Latte*, *Ceci*, *Passata*).
- **External CSV Importer & Offline SQLite Bundle Importer (`scripts/build_offline_food_db.py`).**
