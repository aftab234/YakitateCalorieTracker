# 🗺️ Roadmap & Shipped Milestones — Yakitate (焼きたて) Calorie Tracker

Everything in Yakitate stays **100% local-first, ad-free, and zero-account**, built around our anime baker mascot, Bologna/UniBo daily life, Italian bakeries, and Indian kitchens.

---

## ✅ Shipped in `v1.5.0`
- **🧮 Target Calorie & Nutrient Calculator:** 100% offline **Mifflin-St Jeor + ISSN + EFSA/IOM** calculator inside **Settings → Daily Nutrition Targets** (Prefills your latest weigh-in & goal weight, applies clinical safety floors, and computes kcal, P/C/F, fiber, water, BMI & weeks to goal with zero AI guesswork).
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

## 🚀 Upcoming (Post-`v1.5.0`)
- **Weekly Pantry Meal Planner:** Generate balanced multi-day meal ideas tailored to your calorie/protein targets from local Bologna (*Conad / Lidl / Coop / In's / Mensa UniBo*) and Indian staples.
- **Local `WorkManager` Reminders:** Optional privacy-first reminders for meals, hydration glasses, and fasting window open/close.
- **Home-Screen Glance Widgets:** Compact Material 3 widgets showing remaining calories, protein progress, water intake, and a 1-tap scanner shortcut.
- **Custom Visual Outfit Art Variants:** Additional full custom anime avatar illustrations inside the Wardrobe switcher.
