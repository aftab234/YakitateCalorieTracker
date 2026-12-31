# 🗺️ Roadmap & Shipped Milestones — Yakitate (焼きたて) Calorie Tracker

Everything in Yakitate stays **100% student-first, offline, ad-free, and zero-account**, built around our anime baker mascot, Bologna/UniBo daily life, Italian bakeries, and Indian kitchens.

---

## ✅ Shipped in `v1.13.1`
- **🎯 Accurate Next Meal AI & `SKILL.md` Output Template:** Replaced fake example calories with explicit placeholders, added explicit `kcal` to every logged dish (including overflow sums), showed unambiguous `ALREADY OVER TARGET` / `eaten/target` calorie & macro lines, kept only the primary meal in the summary block, synced `DayContext` with effective `Your limits` + water toggle, reset the `Copied!` button on edits, and showed `+X over` on the Meal Planner chip.

---

## ✅ Shipped in `v1.13.0`
- **🇮🇹 Italy-Default, Modifiable Meal Times:** Defaults to `08:00` / `13:00` / `17:00` / `20:30` / `10:30` (`11:30` / `15:30` / `19:30` windows), editable under **Settings → Meal times** with reset.
- **⚖️ Gram/ml & Portion Scaling in Copy Dialog:** Synced portion ↔ amount inputs and fraction chips for single-item copy; scale multiplier for groups/whole meals while preserving `1×` serving definitions and explicit `0.0` nutrients.
- **✨ Next Meal AI:** Suggests your next meal using today's logs and remaining nutrients via **API key** or a **short copy-pastable Gemini prompt** with **Italian / Indian / Either** cuisine selector and 1-tap logging.

---

## ✅ Shipped in `v1.12.2`
- **🎯 4-Tier Limit Priority (`Your limits > Daily target > Imported file > Catalog plugin`):** Custom entries in **Your limits** now always override imported `SKILL.md` files (Option A: daily weight-goal target fills `min` when you set only a higher calorie `max`; imported file calorie rules apply as written when `Calories` isn't in **Your limits**).

---

## ✅ Shipped in `v1.12.1`
- **🎯 Your Limits Sync with Home & Widget:** Personal/plugin limits for Calories, Protein, Carbs, Fat, Fiber, and Water now drive the Home gauge, macro tiles, hydration card, Baker Companion, Meal Planner, Calendar, Insights, and Home Widget (plus `% of calories` limits).
- **🎯 Daily Weight-Goal Target as Minimum:** Setting only a calorie `max` above your daily weight-goal target automatically uses that target as `min` (gauge tick mark + `min` indicator + Baker Companion range accuracy); setting a lower `max` works cleanly without conflict.

---

## ✅ Shipped in `v1.12.0`
- **🎆 New Year Theme & Icons:** Midnight-indigo & champagne-gold default theme, adaptive launcher icon, nav icons, Diary & Pantry banners, `New Year Celebration` wardrobe outfit, and `New Year / Classic Bakery` switcher in Settings.
- **📏 `ml` / `g` Units Everywhere (`Room v8`):** Full liquid vs solid unit tracking across entities, scanners, online DBs, backups, and UI.
- **✨ Estimate Missing Sugars, Saturated Fat & Sodium:** Offline & AI extrapolator extended with `SUGARS` and `SATURATED_FAT`, respecting explicit `0` vs unknown `?`, plus tightened AI prompts.
- **☕ Auto-Detect Caffeine:** Estimates caffeine across scans/imports, parses EU `"caffeina: XX mg / 100 ml"` label notices, adds editable preview chips, and provides a 1-tap **"Add estimated caffeine"** button in Edit Log (forward-only for old entries).
- **🌍 More Food Databases (Option C):** Live Pantry search (**OFF Italy**, **OFF India**, **OFF Global**, **USDA** with EU carb conversion + optional API key), **`107`** unique bundled Italy/India reference foods (**`566`** total built-in), and upgraded `build_offline_food_db.py` (`IFCT`, `INDB`, `Swiss FSVO`, `CREA`, `CIQUAL`).
- **🍽️ Group Pasted/Shared AI Meals, 💧 Water Tracking Toggle & ⚖️ Fixed Portions:** Group multi-dish AI imports as one Diary card, hide water tracking independently of reminders, and preserve `1×` serving sizes when editing eaten amounts.

---

## ✅ Shipped in `v1.11.2`
- **🍽️ Only the dishes from an AI's reply:** notes and menu advice are no longer logged as food, and the preview names what it left out. AI Skills answers can be longer.

---

## ✅ Shipped in `v1.11.1`
- **📋 Paste meals from another AI:** clearer steps and Import SKILL.md back on that Settings card; "1,240 kcal" in a pasted reply is read as 1240.

---

## ✅ Shipped in `v1.11.0`
- **🧩 Plugins:** 18 optional ones in Settings, several at once with the stricter limit winning, your own limits first, plus import from file.
- **📏 Daily limits:** a minimum or maximum for any nutrient, with progress on the Diary.
- **❔ Unknown instead of 0:** sugars, saturated fat and sodium that were never read show as unknown, and totals as "at least".
- **⚠️ Food warnings:** mark foods with pork, alcohol, meat or any of the 14 EU allergens (not an allergy check).
- **🔔 Your own reminders, 🙈 hidden calories, fasting timer off, and a third calculator option.**

---

## ✅ Shipped in `v1.10.7`
- **No Google cloud backup of your diary:** Android's automatic backup no longer copies app data to your Google account; moving directly to a new phone (Android 12+) still works.

---

## ✅ Shipped in `v1.10.6`
- **✏️ Rename foods, recipes and diary entries:** a pencil in Kitchen & Pantry, a Name field in Edit Log, and a checkbox to rename every logged entry too.
- **Sturdier AI replies:** malformed JSON is repaired and complete items are kept; a provider's temporary 503 is retried once.
- **Plain-words AI errors:** one line per provider, with the technical text behind Show details.

---

## ✅ Shipped in `v1.10.5`
- **✨ Inaccurate? Read with AI:** read a label photo with your own AI provider (1 request), with what differs from offline OCR listed; optional "Always read labels with AI".
- **Anonymous active-user count:** `daily=1` / `monthly=1` on the first update check of the day / month, no ID; can be turned off in Settings.
- **Small decimals in label OCR:** "0,7" no longer becomes 7 when the zero is read as O, the zero or comma is missed, or the number is split at the comma.

---

## ✅ Shipped in `v1.10.4`
- **Re-verify Label via OCR in Edit Log:** for packaged foods, updating that Diary entry in place; Half-way check only for AI-estimated entries; Quick Log's OCR button moved up.
- **Lost decimal commas:** label OCR values like "39" for "3,9" are fixed when impossible as read (sugars > carbs, sat. fat > fat, > 100 g per 100 g), with full-quality label photos.
- **Sodium units:** 43.6 mg no longer becomes 43600 mg (Open Food Facts mg values, OCR "mg" read as "g", AI replies with mg in a grams field).
- **Unit range checks:** misread label basis ("per 10 g"), vitamins with "µg" read as "mg", and Open Food Facts per-serving rescue can no longer produce impossible values.

---

## ✅ Shipped in `v1.10.3`
- **🔍 Half-Way Accuracy Check:** Re-photograph a half-eaten dish so the AI sees inside, then average with (or replace) the first estimate, for single entries and grouped AI meals, with hidden ingredients and a 1-AI-request warning. A highlighted chip on today's AI-estimated Diary cards makes it hard to miss.
- **Decimal Commas:** "82,5 g" and "1,5 pizze" stay one food in Quick Add, voice notes and Plate AI notes.
- **📋 Copy Whole Meals:** Meal-header copy opens Copy to… for the whole meal.

---

## ✅ Shipped in `v1.10.2`
- **📋 Copy to Any Day, Meal & Time:** Pre-filled Copy to… dialog for single entries and whole AI meal groups (Today by default; tomorrow for meal prep, any day, any meal).

---

## ✅ Shipped in `v1.10.1`
- **📅 Date & Time on Every Log:** A pre-filled, one-tap date & time row in every logging dialog (amber when not today) with meal-appropriate default times for backfilled meals, plus date moving in Edit Log and correct Health Connect times.
- **🔀 Move to Another Meal:** Meal picker in Edit Log and a Move to… menu for whole grouped AI meals.
- **🕒 24h / AM-PM Time Format:** Automatic (phone), 24-hour or 12-hour display for all meal times and the time picker.

---

## ✅ Shipped in `v1.10.0`
- **🍽️ Grouped AI Meals (`Room v6`):** Plate AI & Describe AI results logged as one expandable meal card with group name, log time, combined macros, Copy Group to Today & Delete Group.
- **🔥 Burn & 👟 Step Goals:** WHO / ACSM-based active burn & daily steps targets with "left to burn" progress in Diary and Insights.
- **½ Fractional Portions & 🕒 Log Times:** Synced Portions ↔ Grams with fraction chips in Quick Log & Edit Log; `HH:mm` on every entry plus an editable log time.
- **📦 Automatic Default Servings:** Open Food Facts multipack / single-serve pack sizes and OCR pack-weight / 2-column ratio detection.
- **🛠️ Fixes:** Label OCR button layout & wrong-value regression, nested / reasoning-model AI replies, and sugars & saturated fat tracking in Plate / Describe AI.

---

## ✅ Shipped in `v1.9.0`
- **📷+✍️ Photo + Word Description Plate AI & Dual-Source Cross-Check (`DualSourceCrossChecker`, `MultiProviderPlateVisionClient`, `PlateResultSheet`):** Combine a plate photo with a typed/voiced description in one call (or run a 2-call Photo vs Text cross-check) alongside automatic Local Pantry & History cross-checking with 1-tap `Photo/AI`, `2nd Source`, and `Average` selection.
- **🍛 Ingredient → Dish Guesser (`DishInferenceEngine`, `IngredientDishGuesserDialog`, `ScannerScreen`):** Offline + optional AI guesswork inferring Indian regional, Italian dishes & homemade recipes from fragmented Plate AI outputs, OCR'd ingredient labels, or typed ingredients.

---

## ✅ Shipped in `v1.8.3`
- **🏷️ Per-Serving (`per XX g/ml`) Auto-Normalization (`OpenFoodFactsClient`, `NutritionLabelParser`, `LabelVerifySheet`, `PantryRecipesScreen`):** Normalizes online Open Food Facts per-serving listings & offline OCR `per 60g / 250ml` labels to canonical per-100g, plus adds an editable **`Values are per (g/ml)`** converter field in Verify Label & New Food dialogs.
- **🔁 Copy Previous Food & 1-Tap Copy to Today (`DiaryScreen`, `FoodRepository`):** Searchable recent food picker with portion adjustment, per-slot history shortcut, and 1-tap **Copy to Today** on individual food cards.

---

## ✅ Shipped in `v1.8.2`
- **📷 Live Camera First for "Verify via OCR" (`YakitateViewModel`, `ScannerScreen`, `YakitateNavHost`):** Tapping **Verify via OCR** stages the selected food and opens the live **Label OCR** camera with an instruction banner before opening the side-by-side comparison dialog.

---

## ✅ Shipped in `v1.8.1`
- **🎯 Target ↔ Home Consistency (`CalorieArcGauge`, `DiaryScreen`, `YakitateWidgetProvider`):** Added a compact `+<burned> 🔥` label on the Calorie Gauge, aligned **Baker Companion** + **Home Widget** with `effectiveKcalTarget`, wired the **Fiber** target progress bar, and surfaced custom Fasting hour goals (`8–36h`) alongside `14h / 16h / 18h`.

---

## ✅ Shipped in `v1.8.0`
- **🏃 Two-Way Google Health Connect (`HealthConnectManager` + `HealthConnectMapper` + `SettingsScreen`):** On-device sync reading Steps, Active Burned Calories, Workouts (`ExerciseSessionRecord`), and Weight; optional writes for Meals (`NutritionRecord` incl. caffeine & sodium), Water, Weight, and Workouts; and opt-in **Add burned exercise calories to daily target** without double-counting.
- **💪 Unified Activity & Workouts (`Room v5`, `MIGRATION_4_5`, Diary + Insights):** Migrates previously imported workouts + supports manual Workout logging and Health Connect exercise sessions inside a new Diary **Activity & Workouts** card and **Insights → Activity** tab.
- **📦 Full JSON Backup `v2` & Restore (`.json`) (`YakitateExporter` + `FoodRepository`):** Exports `workouts` alongside goals, meals, water, weight, pantry foods, and recipes, and restores `v1`/`v2` `.json` backups directly in **Settings**.

---

## ✅ Shipped in `v1.7.0`
- **🥗 Half & Half (`½ + ½`) Contorni & Veg Sides (`MensaTrayBuilderDialog` + `MensaTrayMatcher` + `PantryMealPlanner`):** Pair any two Mensa side dishes or planner vegetables at `50%` weight each, with bilingual phrase recognition.
- **☕ Dedicated `Beverages` (`Bevande`) Slot & 32-Drink Categorized Coffee/Caffeine Counter (`CoffeeCaffeineCatalog` + `CoffeeCounterDialog`):** Full Beans/Decaf/Orzo/Ginseng/Hot Chocolate/Other catalog, Sugar Level chips (`0/+10/+20/+30 kcal`), caffeine-only toggle, categorized cup badges, and `400 mg` daily caffeine gauge.
- **🍽️ Describe AI ↔ Mensa Tray (`PlateResultDialog` + `guessMensaTrayFromDescription`):** Map natural meal text directly to Mensa UniBo trays or log any AI Scan / Describe AI result as `MENSA_TRAY`.
- **🧩 Dual-Mode AI Skills (`SKILL.md`) & External AI `Share → Yakitate` Bridge (`StructuredMealBlockParser` + `AiSkillDialogs`):** Import local `SKILL.md` markdown plugins for BYOK AI or share/paste outputs from external AI apps with zero API keys — complete with `Total:` arithmetic checksum verification.
- **🇮🇹 100% Italian Localization Audit (`SettingsScreen` + `PantryRecipesScreen`):** Complete Italian coverage across BYOK provider config dropdowns/hints, Offline DB, External CSV Import, Pantry filters, and Food/Recipe dialogs.

---

## ✅ Shipped in `v1.6.2`
- **🥗 Culturally Coherent Italian & Indian Meal Planner (`PantryMealPlanner` + `MealPlannerDialog`):** Keeps Italian/Bologna and Indian meals in coherent regional plates, excludes evening alcohol from Breakfast, pairs Yogurt + Fruit/Nuts cleanly, and makes **`Today Left` slot-aware** (including Breakfast until logged).
- **🍽️ Dedicated Mensa UniBo Lunch Card, `Include Indian dishes` & Ingredient Exclusions:** Separates rotating Mensa UniBo trays into a direct **Build Mensa Tray** shortcut card and adds persisted **`Include Indian dishes`** and **`Exclude ingredients`** filters.
- **📥 4-Schema Multi-File External CSV Importer & Custom Mascot Name:** Auto-detects meal history, weight, profile, and workout CSV files across multi-select imports (applying targets, weight check-ins, fasting hours, exclusions, and custom mascot name, plus resolving generic `"Label"` / `"Lidl nutrition information"` titles), and lets users rename their baker companion in **Settings**.
- **🥐 12 Everyday Supermarket & Student Staples (`459` curated foods):** Added *Bauli Cornetto / Brioche*, *Honey Cheerios*, *Crispy Muesli & Berries*, *8 Cereals & Soy Pan Bauletto*, *Perugina Chocolate*, *Fruit & Fibre Bar*, *Jam-Filled Cookies*, *Indomie Mi Goreng*, *Isabgol (Psyllium Husk)*, *Mango Fresco*, and *Mustard / Senape*.

---

## ✅ Shipped in `v1.6.1`
- **☕ Dedicated Breakfast Planner (`PantryMealPlanner`):** Adds a **Breakfast / Colazione** planning mode featuring *Cappuccino*, *Oat Cappuccino*, *Matcha Latte*, *Masala Chai*, *Cornetto / Brioche*, and *Besan Chilla* ideas with realistic drink caps.
- **🎙️ Voiced Anime Baker & Celebration Screens (`MascotVoicePlayer` + `MascotVoiceDialogs`):** Opt-in offline EN/IT anime baker voice cheers + custom celebration scene cards for streaks, milestone outfit unlocks, Golden Crust goals, hydration, and completed fasts — toggleable on first launch/upgrade, in **Settings**, and in **Baker Cheer Studio**.
- **❄️ Streak Freezes, 7-Day Flame Strip & Evening Nudge:** Earn 1 `❄️` Oven Rest Day per 7 logged days (max 2 stored) to bridge missed days, inspect your 7-day flame strip, and optionally enable a `20:30` **Save-Your-Streak** local reminder.
- **🍽️ Meal Planner Role Fix (`PantryMealPlanner`):** Strictly separates savory protein mains, rice/pasta/grain bases, and veg sides (never putting bread loaves/pretzels in Lunch/Dinner entrees).
- **🥐 Bologna `Cornetto / Brioche` Naming:** Updated all 6 bar/bakery cornetto entries & recipe with clean local Bologna terminology (`Cornetto / Brioche`) via in-place DB migration.
- **📐 Dialog & Wardrobe Wrap Polish:** Replaced cramped dialog `TabRow`s (fixing `"Wardrob\ne"`) with clean single-line segmented pill tabs across **Companion**, **Quick Log**, **Calendar**, **Mensa Builder**, and **Pantry**.

---

## ✅ Shipped in `v1.6.0`
- **🤖 Auto-Guess Mensa Tray (Vision AI Photo + Built-in Bilingual Matcher):** Auto-fill **Menu Completo / Ridotto** + bread & **Yogurt Vipiteno Bianco / alla Frutta** from a tray photo or free-text list, plus multi-line UI truncation fixes.
- **📱 Home-Screen Android Widget:** Remaining kcal, protein & water progress, `+250 ml` button, **Scan** & **Mensa** launcher shortcuts.
- **🔔 Local `WorkManager` Reminders:** Smart offline Lunch, Dinner, Hydration, and Fasting completion notifications in **Settings**.
- **🔖 Saved Meal Presets & Copy Yesterday (`Room v4`):** 1-tap reusable Favorite meal combos and per-slot Copy Yesterday on Diary.
- **🥗 Pantry & Macro Meal Planner:** Suggests meals for remaining daily macros or full 3-day / 7-day Bologna & Indian plans.
- **📊 Trends Charts, Top Contributors & PDF Export:** Protein/kg metric, daily calorie bars, Top Calorie/Sodium/Protein contributors, and A4 PDF report export.
- **🎨 Custom Wardrobe Art Pack:** 4 new character-consistent outfit avatars (**Christmas Toque**, **Bologna Portico**, **Matcha Apron**, **Midnight Baker**).

---

## ✅ Shipped in `v1.5.0`
- **🧮 Target Calorie & Nutrient Calculator:** 100% offline **Mifflin-St Jeor + ISSN + EFSA/IOM** calculator inside **Settings → Daily Nutrition Targets** (Prefills your latest weigh-in & goal weight, applies a minimum calorie floor, and computes kcal, P/C/F, fiber, water, BMI & weeks to goal with zero AI guesswork).
- **🍽️ Home-Page Mensa / UniBo Tray Builder:** Moved Mensa UniBo combos out of **Recipes** (`29` homemade recipes) into an interactive **Menu Completo / Ridotto Primo / Ridotto Secondo** tray builder right on the **Diary** home screen (with full `60 g` portions).
- **♻️ Reuse Previously Eaten Foods:** *"Same as previously eaten?"* matching across **Plate AI**, **Describe AI**, and **Quick Log** for 1-tap macro/sodium reuse.
- **✨ Missing Major Nutrient Extrapolator:** Opt-in **`Estimate missing`** button in Quick Log, Label Verify, Edit Log & AI Result dialogs filling blank `kcal / P / C / F / fiber / sodium` via Atwater math, curated pantry neighbors, category priors, and optional AI refine.
- **🇮🇹 Full Italian & English Localization:** Auto-detects device locale with an instant in-app **System / English / Italiano** switcher in **Settings**.

---

## ✅ Shipped in `v1.4.2`
- **✨ Companion Card & Calendar Pill Polish:** Horizontal non-wrapping `Score` / streak pills, compact chevron on Companion Card, and friendly `"Hydration Started!"` state before the first meal.
- **🗣️ Describe Meal to AI & Quick Pantry Search:** Dedicated **Describe AI** text + voice estimator backed by your BYOK AI stack, **Search Foods** shortcut on Diary, and **Search Pantry / Ask AI Instead** inside **Quick Log**.

---

## ✅ Shipped in `v1.4.1`
- **🎛️ Plate Vision Model Dropdown per Provider (BYOK Settings):** Selectable dropdown list of recommended vision models (plus custom model entry) for **OpenRouter**, **Cloudflare Workers AI**, **Groq**, and **Google Gemini**.
- **📸 Plate Vision Capture Preview, Flexible JSON Parser & Scan Diagnostics:** Immediate *"Capturing plate photo..."* feedback + captured photo thumbnail on upload, result sheet, and error dialog, flexible JSON parsing for bare arrays and alternate keys (`foods`, `dishes`, `ingredients`), and routed-model / response-snippet diagnostics when `0` items are returned.

---

## ✅ Shipped in `v1.4.0`
- **📤 Export & Backup (`CSV` + `JSON`):** Export complete meal history (dates, `MealSlot`, macros, fiber, sugars, saturated fat, salt, sodium, origin) or full portable JSON backups via Android SAF.
- **🗓️ Monthly Calendar View & Streak Heatmap:** Interactive calendar inside **Diary** showing On-Target / Logged / Over-Goal indicators, current & best logging streaks, monthly averages, and 1-tap day jumping.
- **🥐 Interactive Yakitate Baker Companion & Wardrobe:** Daily Balance Score (`0–100`), warm actionable coaching, and unlockable companion styles (`Classic Baker`, `Christmas Toque 🎄`, `Bologna Portico 🍂`, `Matcha Apron 🍵`, `Midnight Baker ✨`).
- **💧 Hydration & ⏱️ Intermittent Fasting Trackers:** Quick `+250 / +500 / -250 ml` water tracking and local fasting window timer (`14:10` / `16:8` / `18:6`) backed by Room `v3` (`MIGRATION_2_3`).
- **⚖️ Weight Trend Graph & 📊 Weekly/Monthly Pattern Insights:** Weight check-ins with Canvas trend line + moving average + target line, plus 7-day / 30-day macro, fiber, and sodium insights.
- **🎙️ Voice & Natural-Sentence Meal Logging:** Speak or type meals (e.g., *"200g besan chilla and 1 cappuccino"*) matched offline against the FTS4 pantry.
- **🔗 Recipe URL & Ingredient Text Importer:** Parse `https://` Schema.org JSON-LD recipes or pasted ingredient lines directly into **New Homemade Recipe**.
- **🔄 Automatic Startup Update Checker:** Silent startup check against `https://anunfatediteration.me/yakitate_version.json` with Settings status card and direct APK download.

---

## 🚀 Upcoming (Post-`v1.13.1`)
- **Automated Backup Sync Prompts:** Optional periodic local reminder to export portable JSON backups before device upgrades.
- **Mensa Weekly Rotation Alerts:** Quick highlight of seasonal Bologna Mensa UniBo menu specials.
- **Downloadable Regional Offline DB Packs:** One-tap optional SQLite bundle downloads built from open datasets (OFF Italy/India, USDA, IFCT/INDB, Swiss FSVO, CIQUAL).
