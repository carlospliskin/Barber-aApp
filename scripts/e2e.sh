#!/usr/bin/env bash
# Q2: pruebas de punta a punta (Maestro) contra Firebase Emulator Suite.
#
# Requisitos: Maestro (`brew install mobile-dev-inc/tap/maestro`), `cd firebase && npm run emulators`
# y el emulador del cliente encendido (`scripts/test-emulator.sh ver cliente`).
# Uso: scripts/e2e.sh            (compila e instala la app QA, siembra y corre e2e/flows en orden)
#      SKIP_BUILD=1 scripts/e2e.sh   (usa el APK QA que ya existe)
#      ANDROID_SERIAL=emulator-5554 ADB_SERVER_PORT=5037 scripts/e2e.sh   (CI u otro emulador)
#      CHICO=1 scripts/e2e.sh   (SMALL-1-c: teléfono chico, 360 × 640 dp con letra al 130 %; al terminar lo regresa)
#
# En la Mac de Carlos el emulador vive en un adb privado (5038) que Maestro no ve: se le conecta al adb
# normal solo ese emulador (127.0.0.1:<puerto adb>) mientras corre la prueba y se desconecta al terminar.
set -euo pipefail
cd "$(dirname "$0")/.."
SERIAL="${ANDROID_SERIAL:-emulator-5700}"
PORT="${ADB_SERVER_PORT:-5038}"
ADB_BIN="${ANDROID_HOME:-$HOME/Library/Android/sdk}/platform-tools/adb"
ADB() { "$ADB_BIN" -P "$PORT" -s "$SERIAL" "$@"; }
APK=app/build/outputs/apk/qa/app-qa.apk
export MAESTRO_CLI_NO_ANALYTICS=1 MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED=true

command -v maestro >/dev/null || { echo "Falta Maestro: brew install mobile-dev-inc/tap/maestro"; exit 1; }
curl -sf http://127.0.0.1:8085 >/dev/null || { echo "Falta Firestore en 8085: cd firebase && npm run emulators"; exit 1; }
curl -sf http://127.0.0.1:9199 >/dev/null || { echo "Falta Auth en 9199: cd firebase && npm run emulators"; exit 1; }
ADB get-state >/dev/null || { echo "No hay dispositivo $SERIAL"; exit 1; }

[ -n "${SKIP_BUILD:-}" ] || ./gradlew -q :app:assembleQa
ADB install -r "$APK" >/dev/null
ADB shell cmd alarm set-timezone America/Mexico_City # la barbería sembrada y e2e/common/manana.js usan esa zona
# E2E-1: la semilla crea la cita de «hoy» y los flujos esperan verla así (agenda del día, «Aún no tienes cita.»).
# Si la medianoche de la Ciudad de México cae a media corrida, «hoy» pasa a «ayer» y fallan 02 o 03 sin que la app
# esté mal. La corrida dura ~10 min: si faltan menos de 25 para las 00:00, se espera a las 00:01.
hhmm=$(TZ=America/Mexico_City date +%H%M)
if [ "$((10#$hhmm))" -ge 2335 ]; then
  espera=$(( (24 * 60 + 1) - (10#${hhmm:0:2} * 60 + 10#${hhmm:2:2}) ))
  echo "E2E-1: son las ${hhmm:0:2}:${hhmm:2:2} en CDMX; espero ${espera} min a que cambie el día antes de sembrar."
  sleep $((espera * 60))
fi
node e2e/seed.mjs

cleanup=()
al_salir() { local c; for c in ${cleanup[@]+"${cleanup[@]}"}; do eval "$c"; done; }
trap al_salir EXIT
if [ -n "${CHICO:-}" ]; then
  ADB shell wm size 720x1280; ADB shell wm density 320; ADB shell settings put system font_scale 1.3
  cleanup+=('ADB shell wm size reset; ADB shell wm density reset; ADB shell settings put system font_scale 1.0')
fi

device="$SERIAL"
if [ "$PORT" != 5037 ]; then
  device="127.0.0.1:$(( ${SERIAL#emulator-} + 1 ))"
  "$ADB_BIN" connect "$device" >/dev/null
  cleanup+=('"$ADB_BIN" disconnect "$device" >/dev/null 2>&1 || true')
fi

maestro --device "$device" test e2e --format junit --output build/e2e-report.xml --test-output-dir build/e2e
