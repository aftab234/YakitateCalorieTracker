# Yakitate Calorie Tracker

A local-first native Android calorie & macro tracker (`com.aftab234.yakitate`) designed for speed, accuracy, and offline reliability—tailored for the **Redmi Note 15 Pro 5G (Italy, Dimensity 7400-Ultra)**.

Repository: `https://github.com/aftab234/YakitateCalorieTracker`

## Architecture
1. **Tier 1 — Offline Barcode & Local Food DB**: CameraX + bundled ML Kit Barcode Scanner checks your local Room SQLite + FTS4 database first, falls back to the live Open Food Facts API when online, and caches results permanently. Includes ~75 curated whole foods & Italian staples plus a Python builder script (`scripts/build_offline_food_db.py`) for importing slim Italy Open Food Facts + USDA bundles.
2. **Tier 2 — Bounding-Box Label OCR + Atwater Verifier**: Bundled offline ML Kit Text Recognition v2 clusters OCR bounding boxes by row `(y)` and column `(x)` to separate *per 100 g* from *per porzione* and `kJ` from `kcal`. Validates macros with:
   `Expected kcal ≈ 4(Protein) + 4(Carbs) + 9(Fat)`
   and highlights suspicious numbers in yellow with one-tap fixes (e.g., `kJ` misread as `kcal` or dropped decimals) plus a side-by-side diff to save local overrides to your **Verified Pantry**.
3. **Tier 3 — Optional BYOK Plate Vision**: Instead of a multi-GB local VLM, **Settings → Vision API (BYOK)** encrypts your own API keys in `AndroidKeyStore` (AES-256-GCM) and sends compressed 1024 px JPEG photos to OpenAI-compatible vision endpoints (**OpenRouter `:free`**, **Cloudflare Workers AI**, **Groq**, **Google Gemini**) with automatic fallback on HTTP `429`.

## Local Build
Requires JDK 21 and Android SDK (API 36):
```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
./gradlew testDebugUnitTest
./gradlew assembleDebug
```
Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## GitHub Releases & Obtainium (for `aftab234`)
1. Generate an upload/release keystore locally (do **not** commit it):
   ```bash
   keytool -genkeypair -v -keystore yakitate-release.jks -alias yakitate -keyalg RSA -keysize 2048 -validity 10000
   base64 -i yakitate-release.jks | pbcopy
   ```
2. In your GitHub repo (`aftab234/YakitateCalorieTracker`) → **Settings → Secrets and variables → Actions**, add:
   - `KEYSTORE_BASE64`
   - `KEYSTORE_PASSWORD`
   - `KEY_ALIAS`
   - `KEY_PASSWORD`
3. Push a version tag (`git tag v1.0.0 && git push origin v1.0.0`) to trigger `.github/workflows/release.yml`, which attaches `Yakitate-v1.0.0.apk` to the GitHub Release.
4. Point **Obtainium** on your Redmi Note 15 Pro 5G to `https://github.com/aftab234/YakitateCalorieTracker` for one-tap APK updates.
