# 🗺️ Future Features Roadmap — Yakitate (焼きたて) Calorie Tracker

Everything planned for upcoming Yakitate releases stays **100% local-first, ad-free, and zero-account**, built around our anime bakery mascot, Bologna/UniBo daily life, Italian bakeries, and Indian kitchens.

---

## Phase 1 — Data Portability & Calendar Overview *(Next Up)*
- **📤 One-Tap Export (`CSV` & `JSON`):**
  - Export your complete Diary meal history (dates, `MealSlot`, calories, macros, fiber, sodium/salt, vitamins & minerals), custom Recipes, and Verified Pantry foods via Android's Storage Access Framework (SAF) — full symmetry with External CSV Import so your data is never locked in.
- **🗓️ Monthly Calendar View & Logging Streak Heatmap:**
  - Interactive monthly calendar sheet inside **Diary** showing color-coded calorie/protein adherence indicators, logging streak count, and tap-to-jump daily macro & micronutrient summaries.

---

## Phase 2 — Bakery Companion, Hydration & Fasting Habits
- **🥐 Interactive Anime Baker Mascot Companion & Seasonal Wardrobe:**
  - Our cheerful Yakitate baker-girl reacts gently on the Diary card to meal logs, balanced protein/fiber days, sodium alerts, and logging streaks — with unlockable seasonal aprons and accessories (Christmas Santa toque, Bologna autumn scarf, spring *pasticceria* hat).
- **💧 Hydration / Water Intake Tracker:**
  - Quick-tap `+250 ml` / `+500 ml` glass & bottle buttons directly on the Diary screen with customizable daily hydration targets (`ml` / `L`) and weekly averages.
- **⏱️ Intermittent Fasting & Eating-Window Timer:**
  - Built-in local `16:8`, `14:10`, `18:6`, or custom eating-window timer with live elapsed/remaining ring progress and optional local reminders at window open/close.

---

## Phase 3 — Deep Insights, Weight & Smart Logging
- **⚖️ Weight & Body Progress Tracker:**
  - Log daily or weekly weigh-ins locally in Room SQLite with a smoothed 7-day moving-average trend line overlaid on the calorie intake graph.
- **📊 Weekly & Monthly Pattern Insights + Meal Balance Score:**
  - On-device analytics highlighting consistent days, protein/fiber habits, sodium hotspots, Mensa UniBo vs home-cooked balance, and a concise post-meal nutritional score with gentle tips.
- **🎙️ Natural-Language Voice & Quick-Sentence Meal Logging:**
  - Speak or type a sentence like *"1 cornetto al pistacchio and cappuccino"* or *"200g besan chilla with 100g curd"* matched directly against the local FTS4 pantry or optional BYOK AI providers.
- **🔗 Recipe URL Importer & Weekly Pantry Meal Planner:**
  - Paste a recipe URL to extract ingredients into Yakitate's editable recipe builder, plus generate simple weekly meal plans built from your stocked Italian supermarket (*Conad / Lidl / Coop / In's*) and Indian pantry items.

---

## Phase 4 — Android System Integration
- **🔔 Privacy-First Local Reminders:** Custom meal-log, hydration, and fasting-window notifications scheduled locally via `WorkManager` with zero cloud push services.
- **📱 Home-Screen Glance Widgets:** Compact Material 3 widgets showing remaining calories, protein progress, hydration count, and a 1-tap scanner launch shortcut.
