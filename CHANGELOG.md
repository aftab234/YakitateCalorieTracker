# 🎆 Changelog — Yakitate (焼きたて) Calorie Tracker

All notable releases of **Yakitate (`com.aftab234.yakitate`)**.

---

## `v1.13.1` — Fix Next Meal AI Over-Target Accuracy & Output Template Placeholders
- **🎯 No More Fake Example Calories in Prompts (`NextMealPromptBuilder`, `AiSkillModels`):**
  - Replaced literal example numbers (`240 kcal`, `190 kcal`, `110 g`) in both `NextMealPromptBuilder` and `YAKITATE_SKILL_FORMAT_SNIPPET` with explicit placeholders (`<Dish name> <grams> g: <kcal> kcal, ...`) labeled `NOT what I ate` / `never treat these as eaten food`, so AI models never mistake the format template for today's intake.
  - Stopped duplicating the format template inside `NextMealPromptBuilder.systemInstructionsForApi` (already appended by `runSkillAssistant`).
- **📊 Explicit `kcal` Units, `eaten / target` Totals & Over-Target Guidance (`NextMealPromptBuilder`):**
  - Every logged dish now includes explicit `kcal` (e.g. `Chana masala (430 kcal)`), and lists over 10 items summarize the remaining dishes with their combined calories (`+2 more (400 kcal)`).
  - Calories now print explicitly as `eaten / target kcal`: e.g. `ALREADY OVER TARGET by 580 kcal (0 kcal left)` when over (no misleading `Remaining: 580` or `(min 0–max 0)`), and macros print as `eaten/target (left or +over)` instead of negative numbers.
  - When already over calories, the prompt asks the AI to recommend skipping extra calories or suggesting only a very light option, and instructs it to put **only the primary meal** in the final Yakitate summary block.
- **🧩 `DayContext` & UI Polish:**
  - `DayContext` ("Share today with AI Skills") now uses your effective `Your limits` calorie target, states `ALREADY OVER TARGET` vs `left`, and respects `waterTrackingEnabled`.
  - `NextMealSuggestDialog`: `Copied!` resets automatically whenever any prompt input changes.
  - `MealPlannerDialog`: the `Rest of today` chip now shows `+X over` / `+X oltre` when over target instead of clamping to `0 kcal`.
- **Tests:** Expanded `NextMealPromptBuilderTest`, `AiSkillParserTest`, and `WellnessSettingsTest` (**`258/258`** passing).

---

## `v1.13.0` — Italy-Default Meal Times, Scaled Copy Dialog & Next Meal AI
- **🇮🇹 Italy-Default, Modifiable Meal Times (`MealSchedule`, `Settings → Meal times`):**
  - Default meal schedule now follows Italian meal hours: **Breakfast `08:00`** (until `11:30`), **Lunch `13:00`** (`11:30–15:30`), **Snack `17:00`** (`15:30–19:30`), **Dinner `20:30`** (`19:30+`), and **Beverages `10:30`**.
  - Editable in **Settings → Meal times** using Material 3 time pickers, with a live active-windows summary and **Reset to Italy defaults** button. Persisted in `WellnessSettings` and included in JSON backup merges.
  - Wired into active slot selection, `LogWhenRow`, default backdated times, and missing-timestamp fallback in Edit Log (while keeping late-evening Snacks/Dinner/Beverages stamped with `now` on today).
- **⚖️ Gram/ml & Portion Scaling in Copy Dialog (`LogCopier.scaleLog`, `CopyLogsDialog`):**
  - Single-item copy now shows synced **Portions (×)** ↔ **Amount (`g`/`ml`)** inputs plus quick fraction chips (`1/2×`, `1×`, `1 1/2×`, `2×`) and live scaled amount/kcal preview.
  - Group and whole-meal copy now show a **Portions / Scale (×)** multiplier with quick chips (`1/2×`, `3/4×`, `1×`, `1 1/2×`, `2×`) and live scaled totals.
  - Scales consumed amounts, macros, fiber, sugars, saturated fat, salt, sodium, and extra nutrients proportionally while keeping the `1×` serving definition (`servingSizeGrams`), `unit`, and explicit known-zero (`0.0`) nutrient keys intact.
- **✨ Next Meal AI Suggestion (`NextMealPromptBuilder`, `NextMealSuggestDialog`):**
  - Suggests your next meal from today's logged foods, remaining kcal/macro budget (including `min`/`max` when set), honest `>=` nutrient headroom (sugars, sat. fat, sodium, and caffeine when present), water (only when water tracking is enabled), avoided flags, optional note, and optional active plugin rules (off by default).
  - Supports **both** a short copy-pastable Gemini prompt (**Either / Italian / Indian** cuisine selector, **Copy Prompt**, **Open AI**, **Share**, **Paste Reply to Log**) **and** direct BYOK API-key suggestions with 1-tap logging when structured dish lines are returned.
  - Accessible from the **Diary** action row (paired beside **Copy Previous**) and from **Meal Planner → Rest of today**.
- **Tests:** Updated `LogMomentTest`, `LogWhenStateTest`, `LogCopierTest`, and `WellnessSettingsTest`, and added `NextMealPromptBuilderTest` (**`256/256`** passing).

---

## `v1.12.2` — 4-Tier Limit Priority (`Your limits` Overrides Imported Files)
- **🎯 Fixed Priority Between `Your limits`, Daily Target & Imported Files (`LimitTier`, `LimitStacker`, `WellnessState`):**
  - Previously, limits typed in **Settings → Your limits** and limits from an imported `SKILL.md` file shared the same tier, so a higher minimum in an imported file (e.g. `1750 kcal`) beat your custom minimum or blocked your daily weight-goal target from acting as `min`.
  - Priority is now **`Your limits` > Daily weight-goal target > Imported plugin files > Built-in catalog plugins**.
  - **Option A behavior:**
    - When you set `Calories` in **Your limits** (even max-only above your daily target), it overrides the imported file's calorie limit and uses your daily weight-goal target as `min` (or no `min` if `max <= daily target`).
    - When you leave `Calories` out of **Your limits**, an active imported file's calorie rule applies as written.
    - Imported plugin files still win over built-in catalog plugins when **Your limits** doesn't define that nutrient.
- **Settings UI Clarity (`LimitsCard`):** Both the active range/source line (e.g. `Calories: 1640–2000 kcal (daily target)`) and the `"asks for a stricter limit. Yours applies."` warning now show together when relevant instead of hiding one another.
- **Tests:** Expanded `PlanLimitsTest` covering all 6 tier combinations (**`249/249`** passing).

---

## `v1.12.1` — Personal Calorie Limits on Home & Daily Target as Minimum
- **🎯 Your Limits Now Drive the Home Page & Widget (`WellnessState.applyLimitsToGoal`):**
  - Setting a personal or plugin limit for **Calories**, **Protein**, **Carbs**, **Fat**, **Fiber**, or **Water** in **Settings → Your limits** now immediately updates the Home **Calorie Arc Gauge**, macro progress tiles, hydration row, **Baker Companion**, **Meal Planner**, **Calendar**, **Insights**, and **Home Widget**.
  - `% of calories` limits (e.g. `saturated_fat_g <= 10%`) now calculate against your active calorie limit rather than the base target.
  - **Settings → Daily Nutrition Targets** now shows a subtle note when **Your limits** overrides the Home calorie target or sets an active minimum.
- **🎯 Weight-Goal Daily Target as Automatic Minimum:**
  - When you set only a calorie **max** above your calculated daily weight-goal target (e.g. target `1640`, max `2000`), your daily target (`1640`) automatically becomes the **minimum** — displayed as a tick mark + `min` indicator on the Home calorie gauge, with full Baker Companion calorie accuracy anywhere inside `[min, max]`.
  - When you set a calorie **max** below your daily target (e.g. target `1640`, max `1500`), Home uses `1500` cleanly with no conflicting minimum. Explicit personal minimums always win.
- **Tests:** Added coverage in `PlanLimitsTest` and `BakeryCompanionEngineTest` (**`248/248`** passing).

---

## `v1.12.0` — New Year Theme, `ml`/`g` Units, Auto Caffeine, More Food Databases & Fixed Portions
- **🎆 New Year Theme, Icons & Mascot Outfit:**
  - Switched default in-app theme and GitHub artwork from Christmas to **New Year** (midnight-indigo & champagne-gold palette, adaptive launcher icon, nav icons, Diary & Pantry hero banners, and **`New Year Celebration`** wardrobe outfit unlocked from day 0).
  - Added an **App theme** switcher (`New Year` / `Classic Bakery`) under **Settings → What to show** so you can switch back anytime.
- **📏 Proper `ml` / `g` Units Everywhere (`Room v8`, `MIGRATION_7_8`, `MeasurementUnit`):**
  - Added `unit` (`"g"` / `"ml"`) across `FoodItemEntity`, `FoodLogEntity`, JSON backups, Quick Log, Label Verify, Plate Results, Pantry cards, Create Food, Diary rows, and structured AI meal imports.
- **✨ Estimate Missing Sugars, Saturated Fat & Sodium (`NutrientExtrapolator`):**
  - Extended offline & AI missing-nutrient estimation to cover **`SUGARS`** and **`SATURATED_FAT`** alongside calories, macros, fiber, and sodium, while respecting known explicit `0` values (`NutrientKnowledge`) instead of overwriting real zeros.
  - Tightened remaining AI prompts (`Plate AI`, `Describe AI`, `Half-Way Check`, `Dish Guesser`, and `extrapolateMissingWithAi`) to request realistic sugars, saturated fat, `unit`, and `caffeine_mg`.
- **☕ Auto-Detect Caffeine & EU Label Notices (`CaffeineEstimator`):**
  - Automatically estimates caffeine (mg) across Quick Log, Plate AI, Label OCR, pasted/shared AI meals, and Open Food Facts/USDA imports, with editable preview chips before logging.
  - Parses EU mandatory `"caffeina: XX mg / 100 ml"` label notices during OCR.
  - Old entries are left untouched (forward-only); added a manual 1-tap **"Add estimated caffeine"** button inside **Edit Log** for missing drinks.
- **🌍 Expanded Food Databases (Option C — Live + Bundled + Offline Builder):**
  - **Live Online Search in Pantry:** Search **Open Food Facts Italy**, **Open Food Facts India**, **Open Food Facts Global**, or **USDA FoodData Central** (with EU available-carb conversion `max(0, carbs - fiber)` and optional free data.gov API key in **Settings**). Tapping a result caches it locally and opens Quick Log.
  - **Bundled Regional Reference Foods (`regional_reference_foods.json`):** Added **`107` unique** generic foods & drinks (`55` Italian + `52` Indian IFCT/INDB), bringing total built-in foods to **`566`**.
  - **Upgraded `scripts/build_offline_food_db.py` & `OfflineBundleImporter`:** Supports `unit`, `serving_label`, `sodium_mg`, `extra_nutrients_json`, multi-country `--country`, EU-normalized `--usda-dir`, `--ifct-csv`, `--indb-csv`, `--swiss-fsvo-csv`, `--crea-csv`, and `--ciqual-csv`.
- **🍽️ Group Multi-Dish Pasted & Shared AI Meals:**
  - `ImportAiMealBlockDialog` and `AiSkillsHubDialog` now include a **"Group as one meal"** toggle with an editable group title so multi-dish pasted/shared AI meals appear as one expandable card in the Diary.
- **💧 Independent Water Tracking Toggle (`WellnessSettings.waterTrackingEnabled`):**
  - Added a **Water tracking** switch under **Settings → What to show** to hide hydration totals/widget counters and remove water penalties from the Baker Companion score while keeping optional local water reminders working.
- **⚖️ Fixed Base Portions (`FoodLogEntity.servingSizeGrams`):**
  - Editing how many `g` / `ml` you ate or drank in **Edit Log** no longer overwrites what `1×` portion represents.
- **Tests:** Added/expanded unit tests for `MeasurementUnit`, `CaffeineEstimator`, `UsdaFoodDataClient`, `FoodLogBuilder`, `CuratedAssetsTest` (regional reference uniqueness), `NutrientExtrapolator`, `OpenFoodFactsClient`, `StructuredMealBlockParser`, `BakeryCompanionEngine`, `WellnessSettings`, and `YakitateExporter` (**`245/245`** passing).

---

## `v1.11.2` — Only the Dishes from an AI's Reply
- **🍽️ Paste or share the whole reply:** notes around the dishes, such as "Daily check: 531 kcal so far", are no longer logged as food. Dishes in a code block are used on their own, and nothing after the total counts. The preview names every line it left out, so you can see nothing is missing.
- **Menu advice isn't food:** table rows and rough ranges like "550-650 kcal" are no longer offered for logging.
- **Longer AI Skills answers:** answers are cut off much later, which helps when several plugins are on or the AI compares a whole menu.
- **Tests:** notes before and after the dishes, menu advice, and dishes that must never be dropped.

---

## `v1.11.1` — Paste Meals from Another AI, Clearly Explained
- **📋 "Paste meals from another AI (SKILL.md)" (Settings):** the card says what it's for again. Add Yakitate's format to your `SKILL.md` in Gemini, ChatGPT or Claude, ask that AI about your meal, then share its reply to Yakitate or tap **Paste AI Meal** on the Diary. No API key needed.
- **Import SKILL.md is back on that card,** next to Copy Format. v1.11.0 had moved it to the Plugins card, where it also stays.
- **"1,240 kcal" pasted from an AI was logged as 1.24 kcal:** calories and sodium written with a thousands comma or point are now read correctly. Decimals in grams ("45,5 g") are unchanged.
- **Pasted lines in backticks:** the total line was counted as a dish, so the meal was logged twice. It no longer is.
- **Tests:** thousands separators and backticks in pasted meals.

---

## `v1.11.0` — Plugins, Daily Limits, Food Warnings & Honest Unknowns
- **🧩 Plugins (`Settings → Plugins`, `PluginCatalog`, `SkillStack`):** 18 ready-made plugins, all off until you install them: less added sugar and saturated fat, lower salt, more fibre and water, caffeine under 200 mg, Ramadan meals, iron-rich foods, gluten-free label check, less lactose, vegan, vegetarian, halal, calcium and vitamin D foods, protein after 65, small meals with protein, Mediterranean-style, more water, fewer decisions, and the Bologna university canteen.
  - **Several at once:** turn on as many as you like. When two disagree, the stricter limit counts; a minimum above a maximum is shown as a conflict.
  - **Your own rules win:** limits you set yourself come before any plugin's, and the app tells you when a plugin is stricter than yours.
  - **See before you install:** a plugin's limits, foods to avoid, reminders, notes and sources are shown first. Removing it takes its limits and reminders away.
  - **Import from file** adds your own private `SKILL.md`. Plugins are text only and can't run code.
  - **Check for new plugins** downloads the whole list, only when you tap it, so the request never shows which plugin interests you.
  - The AI skill you already had stays on after the update.
- **📏 Daily limits (`PlanLimits`):** set a minimum or maximum for any nutrient (`2000`, `90-100`, `10%` of calories, `1.0/kg`). A card on the Diary shows how the day is going.
- **❔ Unknown instead of 0 (`NutrientKnowledge`):** a food whose sugars, saturated fat or sodium were never read no longer counts as 0. Totals show "≥" when some entries don't say, and you can add the missing amount in Edit Log. Entries saved before this version have no record of which zeros were real, so theirs show as unknown.
  - The 459 built-in foods now have **estimated** sugars, saturated fat and sodium.
- **⚠️ Food warnings (`FoodFlags`):** choose what you avoid (pork, alcohol, meat or any of the 14 EU allergens) and foods that contain it are marked in the Diary, pantry, scans, AI results, planner and tray builder. It uses the pack's data from Open Food Facts when there is some, otherwise a guess from the name marked "likely". You can correct each food. **This is not an allergy check: no warning doesn't mean a food is safe.**
- **🔔 Your own reminders:** any text, time and weekdays. Notification text is now hidden on the lock screen when your phone hides private content.
- **🙈 Hide calories and macros** and **turn off the fasting timer** (`Settings → What to show`). Numbers stay visible in Insights, in Settings and where you check an AI estimate or a label.
- **🤖 Include my day:** an optional checkbox in AI Skills sends today's totals, your limits and the foods you avoid along with your question to your own AI provider. Off by default.
- **🧮 Target calculator:** a third option if you'd rather not choose male or female (halfway between the two formulas).
- **💾 JSON backup:** now includes your limits, foods to avoid, reminders and corrected food tags. It asks before including plugins, since they can hold private details.
- **Fixes:**
  - The half-way check averaged a real sugar, saturated fat or sodium value with an unknown 0, halving it.
  - Recipes dropped sugars, saturated fat and sodium; reused foods dropped sugars and saturated fat.
  - Tray presets stored vitamins and caffeine per 100 g instead of for the portion.
  - Applying estimates in Edit Log didn't scale vitamins to the new portion.
- **Tests:** limits, stacking, unknown amounts, food warnings, all 18 plugin files, reminders and backups.

---

## `v1.10.7` — No Google Cloud Backup of Your Diary
- **Your data no longer goes into Android's Google cloud backup (`data_extraction_rules.xml`, `backup_rules.xml`):** Android's automatic backup was left on with nothing excluded. If Google backup was on for the phone, your diary, weight, imported AI skills and settings could be copied to a private backup in your own Google account, which the README's "100% locally on-device" didn't mention. Every storage area is now excluded.
  - **New phone:** moving directly from the old phone still copies your data on Android 12 or later (AI API keys are locked to the old phone, so enter them again). Otherwise use **Settings → Export Full Backup (.json)** and **Restore Full Backup**. That file covers meals, water, weight, workouts, goals, pantry foods and recipes, but not meal presets, fasting history, AI skills or API keys.
  - A backup made by an older version may stay in your Google account until you delete it there.
- **README:** a health disclaimer (EU).
- **Tests:** both rule files exclude every storage area, phone-to-phone transfer stays available, and the manifest uses both files.

---

## `v1.10.6` — Rename Foods, Recipes & Diary Entries, Sturdier AI Replies
- **✏️ Rename anything (`EntryRenamer`):**
  - **Kitchen & Pantry:** a pencil on every food and recipe renames it. If it's already in your diary, a checkbox also renames those entries ("Yogurt (Müller)" keeps its brand; "Dal (1.5 srv)" keeps its servings).
  - **Diary:** Edit Log has a **Name** field. If other entries share the old name, a checkbox renames all of them at once.
  - A renamed built-in food or recipe stays renamed: the app no longer re-adds it under its old name at the next start.
- **AI replies that were rejected now work (`LenientJson`):** some models (Llama 4 Scout in the half-way check, for one) send JSON with a bracket missing or misplaced, a trailing comma, or cut off mid-reply. The reply is repaired, and every complete food item is kept even if the rest is broken. AI label reading gets the same repair.
- **Temporary provider errors are retried:** a 502/503/504 (e.g. OpenRouter's "content safety screening is temporarily unavailable") is retried once after 1.5 s before moving to the next provider.
- **Plain-words AI errors (`AiErrorSummary`):** instead of the raw technical dump, each provider gets one line ("its answer couldn't be read", "temporarily unavailable", "API key rejected, check it in Settings"…), with the full text behind **Show details**. Applies to the half-way check, plate photos, describing a meal and AI label reading.
- **Tests:** broken AI replies (missing, extra and misplaced brackets, trailing commas, cut-off replies), the 503 retry, the error summary, and the rename rules.

---

## `v1.10.5` — AI Label Reading, Small Decimals in Label OCR & Anonymous Active-User Count
- **✨ "Inaccurate? Read with AI" (`AiLabelReader`, `readNutritionLabelJpeg`):** After offline OCR fills the verify sheet from a label photo, one tap sends the same photo to your own AI provider (BYOK, 1 request) to read the nutrition table. The AI reads the per-100 g column, treats commas as decimals ("0,7" = 0.7), and fills the sheet. The sheet then lists where it differs from offline OCR (e.g. *Salt: offline OCR 7 g → AI 0.7 g*), or confirms they agree.
  - **Always read labels with AI:** a switch on the same card reads every scanned label with AI automatically.
  - The product name, brand, barcode, meal and time you entered are kept when the AI's values come in. The lost-comma and unit checks also run on the AI's values.
  - Offline OCR stays the free default. Without an AI key, the card links to Settings.
- **Anonymous active-user count (`UsageCount`):** the first update check of each UTC day adds `daily=1` to the request, and the first of each UTC month `monthly=1` (UTC so a phone counts once per day on the stats page whatever its time zone; every date the user sees stays local), so the developer can count how many people use the app. No ID, no device data, nothing from the diary. It can be turned off in **Settings → App version & updates**.
- **"0,7" read as 7 (`NutritionLabelParser.normalizeNumberText`, `mergeSplitDecimals`):** Text recognition mangles small decimals in a few ways, and each one turned "0,7 g" into 7 g. The parser now repairs them before reading the number:
  - the zero read as the letter O ("O,7g");
  - the zero missed (",7g");
  - the comma missed ("07g"), since labels never print whole numbers with a leading zero;
  - the number split at the comma into two pieces ("0," + "7g", or "0" + ",7g") when the pieces touch. Values in two separate columns stay separate.
- **Tests:** each of these cases, plus "<0,5g", "075g", and ordinary numbers like 10 g, 0 g and 100 g staying unchanged.

---

## `v1.10.4` — Re-verify Labels from Edit Log, Lost Decimal Commas & Sodium Units
- **Re-verify Label via OCR in Edit Log (`FoodLogBuilder`, `startLabelReverifyForLog`):** Entries for packaged foods (barcode, Open Food Facts or a verified label) now show **Re-verify label via OCR** in Edit Log. After you scan and save the label, that Diary entry is recalculated in place with the corrected values (same day, meal, time and amount unless you enter a new one) instead of a duplicate being logged.
- **Half-way check only where it helps:** Edit Log shows **Half-way check (AI)** only for AI-estimated entries (Plate AI, Describe AI, Dish Guesser, AI imports), not for packaged foods.
- **Quick Log:** **Re-verify / Verify Label via OCR** moved above the meal and date & time rows, so it's no longer below the fold.
- **Lost decimal commas in label OCR (`LostDecimalRepair`):** Text recognition sometimes misses the small comma on a label, so "3,9 g" arrived as "39 g" (the parser itself always read "3,9" correctly). Values that are impossible as read are now fixed and shown in an amber note on the verify sheet: sugars above carbs, saturated fat above fat, or macros adding up to more than 100 g per 100 g (the fix that best matches the label's kcal wins). Label photos are also taken at full quality instead of the fastest setting, so commas are easier to read.
- **Sodium 43.6 → 43600 fix:**
  - **Open Food Facts:** some products only have `sodium_value` in **mg** (no per-100 g field). That value was read as grams and multiplied by 1000. Values in a product's own unit are now converted (mg, µg, g), which also fixes vitamins and minerals stored the same way.
  - **Label OCR:** when "mg" is misread as "g", sodium over 40000 mg per 100 g (impossible: pure salt is ~39300 mg) or 1000× what the salt row implies is brought back to mg, and a salt value derived from it is corrected too.
  - **AI replies:** Plate AI, Describe AI and the other AI estimates sometimes put mg into a grams field ("sodium": 436), which was then ×1000. Sodium above 40 g and salt above 100 g are now read as mg.
- **Other unit range checks:**
  - **Label OCR basis:** a misread "per 10 g" (for "per 100 g") multiplied every value ×10. When that makes the values impossible per 100 g (over 905 kcal, or over 100 g of nutrients) and the printed values are not, they're used as per 100 g.
  - **Label OCR vitamins & minerals:** "µg" read as "mg" (or "mg" as "g") made a value 1000× too high. More than 100× the daily reference in 100 g is brought back ÷ 1000 when that makes it plausible (liver-level B12 and similar real values stay).
  - **Open Food Facts:** the fix for products that copied per-serving numbers into the per-100 g fields no longer scales them into impossible values (e.g. 8000 kcal for a 5 g mint).
  - All label fixes are listed in the amber note on the verify sheet, and every value stays editable.
- **Tests:** fibre rows are read whether the label says Fibre, FIBRE, Fibra, Fiber or fibres; "3,9" read with its comma stays 3.9.

---

## `v1.10.3` — Half-Way Accuracy Check, Decimal Commas & Copy Whole Meals
- **🔍 Half-Way Accuracy Check (`HalfwayCheck`, `analyzeHalfwayJpeg`):** First impressions aren't always right — a lasagna can hide more ricotta than its top shows. Halfway through eating, open **Edit Log → Half-way check (AI)** for a single entry, or the **⋮** menu on a grouped AI meal. Photograph the half-eaten dish (camera or gallery), optionally note what you see inside, and the AI re-estimates the **whole original portion** from the visible inside: fillings, layers, sauce, oil.
  - Shows the first estimate, the half-way estimate (with the % difference) and the result per item, and lets you pick **Average of both** (default) or **Half-way only**.
  - For grouped meals it can also find hidden ingredients the first estimate missed (e.g. ghee, butter, a filling) and add them to the group.
  - Warns up front that it uses **1 more AI request** on your own API key.
  - **Hard to miss:** every AI-estimated entry or meal group logged today carries a highlighted **🔍 Halfway through? Look inside** chip right on its Diary card, and the confirmation after logging an AI meal points to it. Once applied, the card shows **✓ Half-way checked** instead (copies can be checked again).
- **Decimal Commas:** Quick Add, voice notes and Plate AI's word cross-check split foods at every comma, so "82,5 g pasta" became "82" and "5 g pasta" and "1,5 pizze" became two foods. A comma between two digits is now always a decimal comma; list commas still separate foods. The workout duration field also accepts "1,5".
- **Copy Whole Meals:** The copy button in each meal header (Breakfast, Lunch, …) now opens the same **Copy to…** dialog for everything in that meal, instead of copying the previous day's meal into the day shown. AI meal groups stay grouped and separate entries stay separate. It only shows when the meal has entries.

---

## `v1.10.2` — Copy to Any Day, Meal & Time
- **"Copy to…" Dialog (`LogCopier`):** The copy button on a Diary entry or a grouped AI meal now opens a small dialog instead of copying straight to Today. It is pre-filled with **Today**, the original meal and that meal's default time, with meal chips and the same 📅 date · 🕒 time row as logging — so you can copy to tomorrow (meal prep), another day, or another meal. The button spells out the result, e.g. **Copy to Today · Lunch**.
- **Fixes:** copies no longer get the time you tapped the button (that wrong time also went to Health Connect); a copied coffee keeps counting toward the day's caffeine; copying a whole AI meal group now also writes to Health Connect, like copying a single entry; a stray tap can no longer silently duplicate an entry.

---

## `v1.10.1` — Date & Time on Every Log, Move to Another Meal & 24h / AM-PM Time Format
- **"When" Row in Every Logging Dialog (`LogWhenRow`, `LogMoment`, `LogTimeDefaults`):** Quick Log (barcode & pantry), Verify Label, Plate AI, Describe AI, Dish Guesser, Mensa Tray, Quick Add, Copy Previous Food, Recipes, Presets, Coffee Counter and AI meal imports now show a pre-filled **📅 date · 🕒 time** row, each one tap from a picker — no extra confirmation step.
  - Defaults to the day the Diary is showing. For today it uses the current time, unless the meal is already over (breakfast after 11:00, lunch after 15:30), in which case it uses that meal's typical time. For other days it uses the meal's typical time: breakfast 08:00, lunch 13:00, snack 16:30, dinner 20:00. Until you pick a time yourself, it follows the meal slot.
  - Turns **amber with "Logging to Thu 17 Dec"** whenever it isn't today, with a 1-tap **Today** reset — so Scanner results can no longer land silently on another day.
  - The confirmation banner names the day when it isn't today (e.g. *Logged Pizza (yesterday)*).
- **Edit Log:** the `HH:mm` text field is replaced by the same date & time chips, so an entry logged on the wrong day can be moved.
- **Move to Another Meal:** Edit Log has a **Meal** picker (Breakfast / Lunch / Dinner / Snack / Beverages) to fix an entry logged under the wrong meal, and grouped AI meal cards have a **Move to…** menu that moves the whole group at once.
- **24-hour / AM-PM Time Format (Settings → Language):** choose **Automatic (phone)**, **24-hour (`13:05`)** or **12-hour (`1:05 PM`)** for Diary entry times, the date & time row and its time picker.
- **Fixes:** backdated entries (including presets, planned meals and copied meals) no longer get stamped with the time you typed them in; Health Connect now writes backdated meals at their real meal time instead of noon; meal celebrations follow the day actually logged.

---

## `v1.10.0` — Grouped AI Meals, Burn & Step Goals, Fractional Portions, Log Times & Label OCR / AI Fixes (`Room v6`)
- **Grouped AI Meals (`Room v6`, `MIGRATION_5_6`, `DiaryScreen`, `PlateResultSheet`, `FoodRepository`):** Multi-item **Plate AI** and **Describe AI** results are now logged as one collapsible meal card (editable group name, item count, log time, combined kcal + P/C/F) with **Copy Group to Today** and **Delete Group**; tap to expand and edit or delete individual items. Every item is still a normal log row, so totals, exports, Trends and Health Connect sync are unchanged.
- **Daily Burn & Step Goals (`NutritionTargetCalculator`, `TargetCalculatorDialog`, `SettingsScreen`, `DiaryScreen`, `ProgressInsightsDialog`):** New **active burn** (`activeBurnTargetKcal`) and **daily steps** (`dailyStepsTarget`) targets based on WHO / ACSM activity guidance (sedentary ~250 kcal → athlete ~750 kcal, +50 kcal when losing weight), editable in Settings. Diary **Activity & Workouts** and **Insights → Activity** show `burned / goal`, **"X kcal left to burn"** (or **Burn goal reached!**) and steps vs goal.
- **Fractional Portions (`PortionFractionParser`, `QuickLogFoodDialog`, `DiaryScreen`):** Synced **Portions ↔ Grams** fields in Quick Log and Edit Log accept `1/2`, `1 1/2`, `½`, `0.75`, `1,5`, plus 1-tap `¼ ⅓ ½ ⅔ ¾ 1 1½ 2` chips. Quick Log shows the detected **default serving** and can save a corrected default serving for that food.
- **Log Times on Every Entry (`DiaryScreen`):** Every Diary entry and meal group now shows its `HH:mm` log time (existing entries already stored it, so no reimport is needed), and **Edit Log** has a **Log Time (HH:mm)** field with a **Now** button.
- **Automatic Default Serving Size (`OpenFoodFactsClient`, `NutritionLabelParser`, `LabelVerifySheet`):**
  - Barcode: falls back to Open Food Facts `quantity` / `product_quantity` when `serving_size` is missing — multipacks (`6 x 35 g` → one `35 g` piece) and single-serve packs (`10–400 g/ml`, e.g. `125 g` yogurt, `330 ml` can) — without ever rescaling per-100g values.
  - Label OCR: detects `Peso netto 125g`, `Net wt`, `1 vasetto (125g)`, `1 barretta = 45g`, `porzioni da 30g`, and infers the serving from the `100g` vs serving column ratio when the serving header is cropped (`400 → 240 kcal` ⇒ `60 g`).
  - Verify Label: **Log Portion Now** follows **Serving (g)** until you edit it yourself.
- **Fixes:**
  - **Label OCR controls:** `Capture Label`, `Gallery`, `Manual` and `Guess Dish` are split over two rows, so `Capture Label` is no longer squeezed to zero width and `Manual` works again; the Verify sheet resets cleanly between scans.
  - **Label OCR wrong values:** a stray gram number (pack weight, `250g`, etc.) is no longer treated as the table basis when the `100g` header is missed; only explicit `per 60g` / `per porzione (60g)` / `serving size` headers rescale values. OCR typos like `1OOg` / `100gr` still match the `100g` column.
  - **AI Meal Estimate errors:** replies wrapped in an outer array (`[{"items":[...]}]`, Cloudflare Llama 4 Scout) and food items that also list `ingredients` are parsed instead of returning 0 items; reasoning models that leave `content` empty fall back to `message.reasoning`; `max_tokens` raised `700 → 1400`.
  - **Sugars & saturated fat** are now requested, parsed, shown and saved for Plate AI and Describe AI items.
  - JSON backups carry the new goal and meal-group fields (older backups still restore).

---

## `v1.9.0` — Photo + Word Description Plate AI, Dual-Source Cross-Check & Ingredient → Dish Guesser
- **Combined Photo + Text/Voice Plate AI & Dual-Source Cross-Check (`MultiProviderPlateVisionClient`, `DualSourceCrossChecker`, `ScannerScreen`, `PlateResultSheet`):**
  - Added an optional **"Describe dish in words"** field (with Voice Mic input) directly inside **Plate AI** so a single multimodal API call uses your text note for dish identity & hidden oil/ghee/ingredients and the photo for portion sizes.
  - Added an opt-in **"Cross-check Photo vs Text separately (2× AI)"** chip when you want independent Photo vs Text estimates compared side-by-side (`±Δ kcal / %`), plus automatic **offline cross-checking** against your Local Pantry (`NaturalMealParser`) & Previously Eaten history (`PreviousMealMatcher`) with 1-tap **`Photo/AI`**, **`2nd Source`**, and **`Average`** actions.
- **Ingredient → Prepared Dish Guesser (`DishInferenceEngine`, `IngredientDishGuesserDialog`, `PlateResultSheet`, `ScannerScreen`):**
  - Bilingual English/Italian/Hindi synonym engine covering 32 regional **Odia**, **Bengali**, **Bihari**, **North/South Indian**, and **Italian/Bologna** signatures (*Odia Dalma*, *Besan Chilla*, *Palak Paneer*, *Litti Chokha*, *Aloo Posto*, *Tagliatelle al Ragù*, etc.) plus all homemade & starter recipes.
  - **Inside Plate AI Results:** Automatically detects when Plate AI returns fragmented ingredients (e.g., *lentils + pumpkin + potato*) and offers a 1-tap **"Looks like: Odia Dalma"** banner preserving the plate's total gram weight with curated pantry macros.
  - **Standalone OCR / Manual Guesser:** Added a **Guess Dish** button in **Label OCR** that captures/reads ingredient text or accepts typed ingredients offline and optionally calls BYOK AI to rank Top 3 prepared dishes (`AI ~%`).

---

## `v1.8.3` — Per-Serving (`per XX g/ml`) Auto-Normalization & Copy Previous Food
- **Online Barcode Per-Serving Normalization (`OpenFoodFactsClient`):** Fetches `nutrition_data_per` alongside `nutriments` and parses `serving_quantity` / `serving_size` (`60 g`, `250 ml`, etc.). Automatically normalizes per-serving-only Open Food Facts listings (`*_serving` / `nutrition_data_per == "serving"`) to per `100g` and rescues malformed OFF entries where per-serving numbers were duplicated into `*_100g`.
- **Offline Label OCR Per-Serving Auto-Detection (`NutritionLabelParser`, `OcrModels`):** Detects any `per XX g / ml` header (e.g., `Per 60g`, `Per 250 ml`, `Per porzione (35g)`) across up to 10 non-nutrient rows regardless of column order, sets `detectedBasisGrams` + `basisUnit`, and normalizes single-column serving labels to canonical per `100g`.
- **Custom `Values are per (g/ml)` Field (`LabelVerifySheet`, `PantryRecipesScreen`):** Added an editable `Values are per (g/ml)` input + quick-tap chips (`100g`, `Serving`) inside **Verify Nutrition Label** and **New Food** dialogs with live per-100g conversion preview, Atwater validation on normalized per-100g values, and automatic scaling on save.
- **Copy Previous Food & Per-Item Copy to Today (`DiaryScreen`, `FoodRepository`, `YakitateViewModel`):** Added a **Copy Previous Food** button & searchable bilingual picker dialog (adjust grams or 1-tap copy into any meal slot), quick history buttons on each slot header, and a 1-tap **Copy to Today** icon on every logged food card.

---

## `v1.8.2` — Live Camera First for "Verify via OCR"
- **Scanner & Pantry OCR Verification Flow (`YakitateViewModel`, `ScannerScreen`, `YakitateNavHost`):** Tapping **Verify via OCR** on an existing barcode match or Pantry food no longer pops the manual override dialog immediately over the camera. Instead, it stages the target food (`pendingFoodForOcr`), opens the live **Label OCR** camera with a bilingual instruction banner, lets you aim and tap **Capture Label** (or choose a photo / **Manual** override), preserves the comparison target if an OCR capture is dismissed, and then displays the side-by-side diff inside `LabelVerifyDialog`.

---

## `v1.8.1` — Target & Diary Home Consistency Polish
- **Calorie Gauge Burned Exercise Indicator (`CalorieArcGauge` + `DiaryScreen`):** Shows a compact **`+<burned> 🔥`** breakdown right under the target when **Add burned exercise calories to daily target** is active, making the adjusted budget immediately clear against Settings.
- **Companion & Home Widget Alignment (`DiaryScreen`, `BakeryCompanionEngine`, `YakitateWidgetProvider`, `FoodRepository`):** Both **Baker Companion** daily coaching/scoring and the **Android Home Widget** now read `effectiveKcalTarget` (caching today's Health Connect active kcal + `Room` workouts) instead of ignoring exercise eat-back calories.
- **Fiber Target Progress Bar (`DiaryScreen`):** Wired `goal.fiberTarget` into the **Fiber** `MacroProgressTile` so the bar fills against your Settings Fiber target instead of showing static `"daily total"`.
- **Custom Fasting Goal Quick-Chip (`HydrationAndFastingRow`):** Automatically includes any custom saved `fastingTargetHours` (`8–36h`, e.g., `9h`) alongside `14h / 16h / 18h` chips with safe `24 - target` formatting.

---

## `v1.8.0` — Two-Way Google Health Connect, Unified Activity & Workouts (`Room v5`) & Full JSON Backup Restore
- **Two-Way Google Health Connect Integration (`androidx.health.connect:connect-client:1.1.0`):**
  - Strictly local on-device Android Health Connect bridge (`HealthConnectManager`, `HealthConnectMapper`, `HealthConnectRationaleActivity`) — zero third-party servers.
  - **Reads:** Daily Steps (`StepsRecord`), Active Burned Calories (`ActiveCaloriesBurnedRecord`), Exercise Sessions (`ExerciseSessionRecord`), and recent Body Weight (`WeightRecord`).
  - **Optional Writes (`hcWriteEnabled`, default ON):** Syncs logged meals (`NutritionRecord`, including fiber, sugars, saturated fat, sodium, and caffeine), water increments (`HydrationRecord`), weight check-ins (`WeightRecord`), and manually logged workouts (`ExerciseSessionRecord`).
  - **Opt-In Daily Target Adjustment (`eatBackExerciseKcal`, default OFF):** Configurable in **Settings → Google Health Connect** to add burned exercise calories (with double-count prevention via `resolveDisplayedBurnedKcal`) onto the daily calorie budget in **Calorie Gauge** and **Meal Planner**.
- **Unified Activity & Workouts (`Room v5`, `MIGRATION_4_5`):**
  - Promoted external CSV imported workouts out of legacy `SharedPreferences` into a first-class `workout_logs` Room table (`WorkoutLogEntity`, deduplicated by `externalKey`) with automatic startup migration (`migrateLegacyImportedWorkoutsIfAny`).
  - Added a Diary **Activity & Workouts** summary card, a bilingual **Log Workout** modal (`LogWorkoutDialog`), and a new **Activity / Attività** tab inside **Companion & Insights** (`ProgressInsightsDialog`).
- **Full JSON Backup `v2` & In-App Restore (`YakitateExporter`, `FoodRepository`, `SettingsScreen`):**
  - Extended `YakitateExporter` full JSON backups (`schema v2`) to export and parse `workouts` while remaining backwards-compatible with `v1` backups lacking `workouts`.
  - Added **Restore Full Backup (`.json`)** directly inside **Settings**, restoring goals, meals, water logs, weigh-ins, verified pantry items, homemade recipes, and workouts idempotently.

---

## `v1.7.0` — Beverages Slot, Coffee & Caffeine Counter, ½+½ Contorni, Dual-Mode AI Skills (`SKILL.md`), Describe AI ↔ Mensa Tray & 100% Italian Audit
- **Two Half-and-Half Contorni (`½ + ½`) across Mensa Builder & Meal Planner (`MensaTrayBuilderDialog`, `MensaTrayMatcher`, `PantryMealPlanner`, `MealPlannerDialog`):**
  - Added a **`Half & Half Contorno (½ + ½)`** toggle in **Create Your Mensa Menu** (`MensaTrayBuilderDialog`) to pair any two side dishes at `50%` gram weight (`½`), updating `MensaTrayMatcher` to detect phrases like *"half broccoli half carrots"* or *"mezzo spinaci mezzo patate"*.
  - Added **`Half & Half Veg Sides (½ + ½)`** in **Pantry & Macro Planner** to pair two complementary veg sides on Lunch and Dinner plates.
- **Dedicated `Beverages` (`Bevande`) Meal Slot & Anime Drink Icon (`MealSlot.BEVERAGES`):**
  - Added a dedicated 5th meal slot (**Beverages / Bevande**) with a custom transparent anime cappuccino sticker icon (`icon_meal_beverages.webp`), keeping drinks organized outside **Snacks** and keeping 4-meal food planning intact (`PLANNED_SLOTS`). External CSV `beverage`/`drink` rows now import into **Beverages** too.
- **Categorized Coffee & Caffeine Counter (`CoffeeCaffeineCatalog` + `CoffeeCounterDialog` + Diary Card):**
  - Built a 32-drink catalog matching UniBo vending machines plus **Ginseng** (**Caffè in grani** `11`–`20`, **Decaffeinato** `51`–`56`, **Orzo** `41`–`46`, **Ginseng** `G1`–`G6`, **Cioccolate** `38`–`39`, **Altre Bevande** `37` & `47`), complete with **Sugar Level** chips (`0` / `+10` / `+20` / `+30 kcal`), a **caffeine-only (`0 kcal`)** vs **calories + Beverages** mode, categorized cup counts, and an **EFSA `400 mg` daily caffeine gauge**.
- **Describe AI ↔ Mensa Tray Integration (`MensaTrayBuilderDialog`, `PlateResultSheet`, `MultiProviderPlateVisionClient`):**
  - Added **`AI Describe`** directly inside **Create Your Mensa Menu** (`guessMensaTrayFromDescription`) alongside offline matching & tray photo AI, plus a **`Log as Mensa Tray`** option inside **Plate AI / Describe AI** (`PlateResultDialog`) and the structured AI importer (`entryOrigin = "MENSA_TRAY"`).
- **Dual-Mode AI Skills (`SKILL.md`) & External AI Bridge (`AiSkillModels`, `StructuredMealBlockParser`, `AiSkillDialogs`, `AndroidManifest.xml`, `SettingsScreen`):**
  - **Mode 1 — External AI (Zero API Keys):** Register Android `ACTION_SEND` (`text/plain`) so users can **Share → Yakitate** directly from Gemini, ChatGPT, or Claude (plus 1-tap **Copy `SKILL.md` Output Format**, **Paste AI Meal**, and optional saved AI/Skill shortcut URL).
  - **Mode 2 — In-App `SKILL.md` Runner (BYOK):** Import local `.md` / `SKILL.md` files (with YAML frontmatter parsing) in **Settings**, attach optional photos, run configured BYOK AI providers (`runSkillAssistant`), and log parsed meals in one tap.
  - **`Total:` Arithmetic Checksum Guard (`StructuredMealBlockParser`):** Cross-checks every AI-reported `Total:` line against the computed sum of parsed dishes, surfaces an amber mismatch warning whenever AI arithmetic drifts, and always logs the verified computed dish totals.
- **100% Italian Localization Audit (`SettingsScreen`, `PantryRecipesScreen`, `PlateVisionModels`, `YakitateStrings`):**
  - Translated all remaining hardcoded English labels across BYOK Vision settings & provider dropdown hints, Offline DB, External CSV Import, App Updates, all 4 **Kitchen & Pantry** filter groups (`FoodCuisineFilter`, `CanteenCourseFilter`, `BakerySubFilter`, `RecipeCategoryFilter`), and Food/Recipe creation & logging dialogs.

---

## `v1.6.2` — Culturally Coherent Meal Planner, 4-Schema External Importer, Custom Mascot Name & Everyday Staples
- **Slot-Aware `Today Left` & Realistic Culture Pairing (`PantryMealPlanner`):**
  - `Today Left` now automatically includes **Breakfast** whenever Breakfast has not been logged yet (skipping it once logged), and splits into realistic remaining slots throughout the day.
  - Enforces **culturally coherent plates** so Italian/Bologna meals (*Tagliatelle al Ragù*, *Grilled Chicken + Pasta + Zucchine*, *Cornetto / Brioche + Cappuccino*, *Greek Yogurt + Fruit + Almonds*) never randomly mix with Indian meals (*Palak Paneer / Besan Chilla / Basmati Rice / Masala Chai*).
  - Fixes breakfast drink & yogurt/fruit rules: blocks evening/alcohol/boba drinks (`Spritz`, `Birra`, etc.) from Breakfast, prevents duplicate yogurts, and pairs yogurt cleanly with fresh fruit & nuts.
- **Separate Mensa UniBo Option, `Include Indian dishes` & Excluded Ingredients Filter (`MealPlannerDialog`):**
  - Removed rotating Mensa UniBo items from auto-shuffled plans and added a dedicated **"🍽️ Eating at Mensa UniBo for Lunch?"** card right inside the planner linking straight into **Create Your Mensa Menu** (`MensaTrayBuilderDialog`).
  - Replaced `Bologna & Mensa` with **`Italian & Bologna`** and added persisted **`Include Indian dishes`** and **`Exclude ingredients`** filters (`FoodRepository` `SharedPreferences`) applied across every planning mode.
- **4-Schema Multi-File External CSV Importer & Generic Title Fix (`BitePalCsvParser` + `BitePalImporter`):**
  - Auto-detects all 4 external export schemas for meal history, weight check-ins, profile targets, and workout logs across single or multi-file selection: imports meals, upserts weight check-ins (`kg`/`lb`), stores workouts, and applies profile goals (Mifflin-St Jeor target recalculation, fasting window, companion name, and excluded ingredients).
  - Resolves generic placeholder names (*"Lidl nutrition information"*, *"Nutrition facts"*, *"Label"*) to the primary ingredient before logging or saving to Pantry.
- **Custom Mascot Name (`SettingsScreen` + `DiaryScreen` + `MascotVoiceDialogs`):** Rename Yakitate's baker mascot anytime in Settings (persisted across Companion Card, Cheer Studio, and celebration dialogs).
- **12 Missing Everyday Italian & Student Staples (`+12` → `459` curated foods):** Added *Bauli Cornetto / Brioche*, *Honey Cheerios*, *Crispy Muesli & Berries*, *8 Cereals & Soy Pan Bauletto*, *Perugina Dark (70%) & Milk Chocolate*, *Fruit & Fibre Bar*, *Jam-Filled Cookies*, *Indomie Mi Goreng*, *Isabgol / Psyllium Husk*, *Mango Fresco*, and *Senape / Mustard*.

---

## `v1.6.1` — Breakfast Planner, Voiced Anime Baker & Streak Freezes + Wardrobe & Bologna `Cornetto / Brioche`
- **Dedicated Breakfast Planner (`PantryMealPlanner` + `MealPlannerDialog`):** Added a **Breakfast / Colazione** planning mode with realistic drink caps featuring *Cappuccino*, *Oat Cappuccino*, *Matcha Latte*, *Masala Chai*, *Spremuta*, *Cornetto / Brioche*, and *Besan Chilla* pairings with 1-tap **Log Now**.
- **Voiced Cute Anime Baker Companion & Celebration Screens (`MascotVoicePlayer` + `MascotVoiceDialogs`):** Added 8 offline bilingual (**English** & **Italian**) anime baker voice cheer clips + 2 custom celebration scene cards (`mascot_celebrate_streak`, `mascot_cheer_hydration`) for Streak Kept, Milestone Outfit Unlock, Golden Crust Goal, Hydration Goal, and Fasting Complete celebrations, plus an interactive **Baker Cheer Studio**. Opt-in prompt appears on first launch and `v1.6.1` upgrades, with live toggles in **Settings**, celebration modals, and Cheer Studio (respecting silent/vibrate mode cleanly).
- **Streak Freezes (`❄️ Oven Rest Day`), 7-Day Flame Strip & Evening Nudge (`BakeryCompanionEngine` + `YakitateReminderWorker`):** Automatically earns 1 `❄️` Streak Freeze per 7 logged days (up to 2 stored) to bridge missed days seamlessly, displays a **7-Day Flame Strip (`🔥 / ❄️`)** in Calendar & Companion modals, and adds an opt-in **Save-Your-Streak (`20:30`)** local WorkManager nudge.
- **Pantry & Macro Meal Planner Fix (`PantryMealPlanner`):** Fixed cuisine and role filtering so Lunch and Dinner plates strictly pair savory protein dishes + pasta/rice/grain mains + vegetable sides (never picking Lidl/forno bread loaves like *Baguette* or *Brezel* as main entrees), and formatted **Meal Planner** macro rows cleanly without clipping.
- **Bologna `Cornetto / Brioche` Local Terminology (`curated_foods.json` + `curated_recipes.json` + `CuratedFoodSeeder`):** Renamed all 6 *Cornetto* bar/forno entries to **`Cornetto / Brioche`** (e.g., *Cornetto / Brioche alla Crema / Cioccolato*, *Cornetto / Brioche Vuota*, *Cornetto / Brioche Integrale al Miele*) plus updated **Bologna Bar Breakfast** with automatic in-place Room DB migration (`CURRENT_RECIPES_VERSION = 6`).
- **Wardrobe Tab & Narrow-Dialog UI Audit (`ProgressInsightsDialog`, `QuickAddDialog`, `CalendarOverviewDialog`, `MensaTrayBuilderDialog`, `PantryRecipesScreen`):** Replaced cramped `TabRow`s inside dialogs (eliminating `"Wardrob\ne"` mid-word wrapping) with crisp single-line pill tabs, converted narrow legend/chip rows to `FlowRow`, and added single-line ellipsis safety on action buttons.

---

## `v1.6.0` — Home Widget, WorkManager Reminders, Saved Presets, Meal Planner, Trends PDF, Hybrid Mensa Tray Guesser & Custom Wardrobe Avatars
- **Auto-Guess Mensa Tray (BYOK Vision AI Photo + Built-in Offline Matcher) + UI Readability Fixes (`MensaTrayMatcher`):** Inside **Create Your Mensa Menu**, snap/pick a photo of your Mensa tray to let your configured Vision AI match every plate, bread roll, and yogurt cup to the official UniBo menu, or type dishes (*e.g. `lentil pasta, trout, broccoli, whole bread, plain yogurt`*) for instant bilingual offline matching. Also fixed single-line text truncations across Yogurt extras (`Bianco` vs `alla Frutta` clearly displayed), Reuse History, Action Tiles, Companion Card, Calendar title, and Top Contributors.
- **1. Home-Screen Android Widget (`YakitateWidgetProvider`):** Resizable Material-palette home widget showing remaining calories, progress bar, protein & water intake, your active baker outfit avatar, and 3 quick actions (`+250 ml` water toggle, **Scan**, **Mensa** Tray Builder).
- **2. Local Smart Reminders (`WorkManager`, 100% Offline):** Opt-in notifications in **Settings** for **Lunch (12:45)**, **Dinner (19:45)**, **Hydration (every 3h)**, and **Fasting Goal Completion** — automatically skipping meal alerts when you've already logged that slot or met your water goal.
- **3. Saved Meal Presets ("Favorites") & Copy Yesterday (`Room v4`, `MIGRATION_3_4`):** Save any logged meal slot or Mensa UniBo tray as a reusable **Favorite** (`BookmarkAdd`), re-log anytime from **Diary → Saved Favorites**, or tap **Copy** on any slot header to duplicate yesterday's meal into today.
- **4. Weekly Pantry & Macro Meal Planner (`PantryMealPlanner` + `MealPlannerDialog`):** Generates balanced remaining-budget suggestions for today or full 3-day / 7-day rotating meal plans across **All Pantry**, **Bologna / Mensa**, **Indian Kitchen**, and **High Protein** pools.
- **5. Weekly Macro/Micro Trends, Top Contributors & PDF Summary Report (`NutritionTrendsAnalyzer` + `NutritionPdfReportExporter`):** Added **Protein g/kg**, a Canvas daily calorie bar chart, selectable **Top Calorie / Sodium / Protein Contributors**, and 1-tap A4 **PDF Report** export inside **Companion → Insights**.
- **6. Custom Companion Wardrobe Art (`CompanionArt`):** Added 4 new character-consistent baker outfits matching the original anime mascot (**Christmas Toque**, **Bologna Portico**, **Matcha Apron**, **Midnight Baker**).

---

## `v1.5.0` — Mensa Tray Builder, Reuse Previously Eaten, Full Italian App, Target Calculator & Nutrient Extrapolator
- **Target Calorie & Nutrient Calculator (`NutritionTargetCalculator` + `TargetCalculatorDialog`):** Clinical, 100% offline target calculator accessible directly inside **Settings → Daily Nutrition Targets → Calculate Targets**. Computes resting BMR (**Mifflin-St Jeor, 1990**), **TDEE**, safe fat-loss/maintenance/lean-gain calorie targets (`1,500 kcal` Male / `1,200 kcal` Female safety floors), **ISSN** protein, **EFSA/WHO** fats & Atwater carbs, **IOM** fiber (`14 g / 1,000 kcal`), **EFSA** hydration, current → goal BMI, and projected weeks — with 1-tap **Apply & Save Targets**.
- **Home-Page Mensa / UniBo Tray Builder (`MensaTrayBuilderDialog`):** Replaced the 5 hardcoded Mensa combos (and half-bread-roll artifact) from **Recipes** (`34` → `29` genuine homemade recipes) with an interactive **Eating at Mensa / Canteen? → Build Tray** card right on **Diary** (plus a shortcut under **Pantry → UniBo Canteens**). Pick **Menu Completo**, **Ridotto Primo**, or **Ridotto Secondo**, choose each dish, and add bread/yogurt extras with full portions (full `60 g` roll).
- **Reuse Previously Eaten Foods (`PreviousMealMatcher`):** Both **AI Scan / Describe AI** (`PlateResultDialog`) and **Quick Log** automatically match against your logged meal history, asking *"Same as previously eaten?"* so you can 1-tap reuse your exact saved calories, macros, fiber, and sodium instead of re-estimating.
- **Missing Major Nutrient Extrapolator (`NutrientExtrapolator` + `ExtrapolateNutrientsDialog`):** Non-intrusive **`Estimate missing`** button inside **Quick Log**, **Label Verify**, **Edit Log**, and **Plate/AI Result** dialogs whenever major fields (`kcal`, `P/C/F`, `fiber`, or `sodium`) are blank/zero (while skipping pure animal/oil zero-fiber items). Proposes transparent values via Atwater math, curated/verified pantry neighbor matching, and category priors — plus an optional **`Ask AI to Refine`** action and upgraded AI prompts requesting `fiber_per_100g` & `sodium_mg_per_100g`.
- **Full Italian (`it`) + English (`en`) App Version (`YakitateStrings`):** Translates navigation tabs, Diary, Companion insights, Mensa Tray Builder, Calendar, Scanner, Pantry, Extrapolation, and Settings into natural Italian — automatically matching your phone language or toggleable anytime in **Settings → App Language / Lingua** (`System`, `English`, `Italiano`).

---

## `v1.4.2` — Companion & Calendar UI Fix + Describe Meal to AI + Search Foods Shortcut
- **Companion Card & Calendar Pill Layout Fix:** Put the Companion badge pill on its own crisp horizontal row (no more vertical `Score 5` / `0d` text wrapping), replaced `"Insights"` button bloat with a compact chevron, shortened `"Monthly Diary Calendar"` → `"Monthly Calendar"` with single-line streak badge, and added a helpful **`"Hydration Started!"`** state when water is logged before the day's first meal.
- **Describe Meal to AI (`DescribeMealAiDialog` + `MultiProviderPlateVisionClient.analyzeMealDescription`):** Describe homemade dishes, restaurant meals, or mixed plates via text or voice (`RecognizerIntent`), estimate grams & macros using your configured BYOK AI providers (with automatic `429` fallback), and adjust sliders before logging (`entryOrigin = "AI_DESCRIBE"`).
- **2×3 Diary Action Grid & Pantry Search Shortcut:** Reorganized Diary quick actions into **Barcode / Label OCR / Plate AI** and **Search Foods / Describe AI / Quick Add**, plus added **"Search Pantry"** and **"Ask AI Instead"** shortcuts directly inside `QuickAddDialog`.

---

## `v1.4.1` — Plate Vision Model Dropdowns, Capture Preview & Flexible Parser
- **Provider Model Dropdowns in BYOK Settings (`SettingsScreen` + `PlateVisionModels`):** Added a selectable **Recommended Vision Models** dropdown menu alongside custom model entry for every provider (**OpenRouter**, **Cloudflare Workers AI**, **Groq**, and **Google Gemini**) and switched OpenRouter's default to `google/gemma-4-31b-it:free`.
- **Plate Scan Capture Feedback & Photo Preview (`ScannerScreen` + `PlateResultDialog`):** Added immediate *"Capturing plate photo..."* feedback, shows the captured photo thumbnail + KB size while uploading, and renders the captured photo thumbnail in both the result sheet and error dialog so you can confirm the exact frame sent.
- **Flexible Plate JSON Parser & Routed-Model Diagnostics (`MultiProviderPlateVisionClient`):** Now parses bare JSON arrays, alternate wrapper keys (`foods`, `dishes`, `ingredients`, `meal`, `plate`, `results`), unit-suffixed numbers (like `"160g"`), and multi-part message content arrays, while surfacing the actual routed model ID and a short reply preview when `0` items are returned.

---

## `v1.4.0` — Calendar, Export, Baker Companion, Habits & Update Checker
- **Monthly Calendar View & Streak Heatmap:** Interactive calendar dialog in **Diary** with On-Target / Logged / Over-Goal adherence indicators, current & best streak tracking, monthly calorie averages, selected-day macro preview, and 1-tap date jumping.
- **Data Portability & Backup (`CSV` + `JSON`):**
  - **Settings → Export & Backup** (plus Calendar shortcut): export complete meal history (`date, meal_slot, name, grams, kcal, macros, fiber, sugars, sat_fat, salt, sodium_mg, origin`) via RFC-4180 CSV or export a full portable JSON backup (goals, meals, hydration, weight check-ins, custom pantry foods, and recipes).
- **Yakitate Baker Companion, Daily Balance Score & Seasonal Wardrobe:**
  - Interactive Diary companion card scoring daily calorie/protein/fiber/hydration/sodium balance (`0–100`) with warm actionable feedback and unlockable companion wardrobe styles (`Classic Baker`, `Christmas Toque 🎄`, `Bologna Portico 🍂`, `Matcha Apron 🍵`, `Midnight Baker ✨`).
- **Hydration & Intermittent Fasting Trackers:**
  - Quick-tap **Hydration** (`+250 / +500 / -250 ml`) and **Intermittent Fasting** (`14h / 16h / 18h` timer with live elapsed progress) backed by Room `v3` (`MIGRATION_2_3`).
- **Weight Progress Trend Graph & Weekly/Monthly Pattern Insights:**
  - Log weigh-ins (`kg` + note), inspect a Canvas trend line with 3-point moving average & target weight line, and view 7-day / 30-day macro, fiber, and sodium insights.
- **Voice & Natural-Sentence Meal Logging + Recipe URL / Text Importer:**
  - Speak or type a meal sentence (e.g., *"200g besan chilla and 1 cappuccino"*) in **Quick Log** to match local pantry items offline, or import ingredients directly from `https://` recipe pages (Schema.org JSON-LD) or pasted lists inside **New Homemade Recipe**.
- **Automatic Startup Update Checker (`anunfatediteration.me`):**
  - `AppUpdateChecker` automatically checks `https://anunfatediteration.me/yakitate_version.json` on startup (and manually from **Settings → App Version & Updates**) with a 5s silent offline timeout, update dialog, changelog preview, *"Skip vX"*, and direct APK download.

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
