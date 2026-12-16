#!/usr/bin/env bash
# BR-5-b: capturas de Google Play con datos de demostración (e2e/capturas/seed.mjs) en el emulador del cliente.
# Requisitos: los de scripts/e2e.sh (Firebase encendido y `scripts/test-emulator.sh ver cliente`).
# Uso: scripts/capturas-play.sh [flujo…]   (por defecto todos los de e2e/capturas; SKIP_BUILD=1 usa el APK QA que ya existe)
# Deja las capturas de 1080 × 1920 en ../diseno/play/negro-oro/capturas (fuera de git).
set -euo pipefail
cd "$(dirname "$0")/.."
SERIAL="${ANDROID_SERIAL:-emulator-5700}"
PORT="${ADB_SERVER_PORT:-5038}"
ADB_BIN="${ANDROID_HOME:-$HOME/Library/Android/sdk}/platform-tools/adb"
ADB() { "$ADB_BIN" -P "$PORT" -s "$SERIAL" "$@"; }
APK=app/build/outputs/apk/qa/app-qa.apk
OUT="$(cd .. && pwd)/diseno/play/negro-oro/capturas"
RAW="build/capturas"
export MAESTRO_CLI_NO_ANALYTICS=1 MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED=true
curl -sf http://127.0.0.1:8085 >/dev/null || { echo "Falta Firestore en 8085: cd firebase && npm run emulators"; exit 1; }
[ -n "${SKIP_BUILD:-}" ] || ./gradlew -q :app:assembleQa
ADB install -r "$APK" >/dev/null
ADB shell cmd alarm set-timezone America/Mexico_City
# Barra de estado limpia: modo demostración (hora 10:00, batería llena, sin avisos).
ADB shell settings put global sysui_demo_allowed 1
ADB shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null
ADB shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1000 >/dev/null
ADB shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null
ADB shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 >/dev/null
ADB shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null
device="$SERIAL"
cleanup() {
  ADB shell am broadcast -a com.android.systemui.demo -e command exit >/dev/null 2>&1 || true
  [ "$device" = "$SERIAL" ] || "$ADB_BIN" disconnect "$device" >/dev/null 2>&1 || true
}
trap cleanup EXIT
if [ "$PORT" != 5037 ]; then
  device="127.0.0.1:$(( ${SERIAL#emulator-} + 1 ))"
  "$ADB_BIN" connect "$device" >/dev/null
fi
rm -rf "$RAW" && mkdir -p "$RAW" "$OUT"
flows=("$@"); [ ${#flows[@]} -gt 0 ] || flows=(cliente dueno)
for f in "${flows[@]}"; do
  node e2e/capturas/seed.mjs
  maestro --device "$device" test --test-output-dir "$RAW/$f" "e2e/capturas/$f.yaml"
done
python3 scripts/play_assets.py --capturas "$RAW" "$OUT"
