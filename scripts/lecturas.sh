#!/usr/bin/env bash
# ESC-1: cuántas lecturas de Firestore (lo que cobra) gasta cada recorrido de Maestro.
# Corre los flujos de e2e/ uno por uno en el emulador cliente con el medidor encendido (core/firebase/ReadMeter.kt)
# y deja la tabla en build/lecturas.md. Requisitos: los de scripts/e2e.sh. SKIP_BUILD=1 usa el APK QA ya hecho.
set -euo pipefail
cd "$(dirname "$0")/.."
SERIAL="${ANDROID_SERIAL:-emulator-5700}"
PORT="${ADB_SERVER_PORT:-5038}"
ADB_BIN="${ANDROID_HOME:-$HOME/Library/Android/sdk}/platform-tools/adb"
ADB() { "$ADB_BIN" -P "$PORT" -s "$SERIAL" "$@"; }
export MAESTRO_CLI_NO_ANALYTICS=1 MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED=true

curl -sf http://127.0.0.1:8085 >/dev/null || { echo "Falta Firestore en 8085: cd firebase && npm run emulators"; exit 1; }
[ -n "${SKIP_BUILD:-}" ] || ./gradlew -q :app:assembleQa
ADB install -r app/build/outputs/apk/qa/app-qa.apk >/dev/null
ADB shell cmd alarm set-timezone America/Mexico_City
ADB shell setprop log.tag.BarberiaReads DEBUG
trap 'ADB shell setprop log.tag.BarberiaReads INFO' EXIT # apagado otra vez (DEBUG lo enciende)
node e2e/seed.mjs

device="$SERIAL"
if [ "$PORT" != 5037 ]; then
  device="127.0.0.1:$(( ${SERIAL#emulator-} + 1 ))"
  "$ADB_BIN" connect "$device" >/dev/null # Maestro usa el adb por defecto
fi

out=build/lecturas; rm -rf "$out"; mkdir -p "$out"
flows=$(sed -n '/flowsOrder:/,$p' e2e/config.yaml | grep -oE '[0-9]{2}_[a-z_]+')
for f in $flows; do
  ADB logcat -c
  if maestro --device "$device" test "e2e/flows/$f.yaml" >"$out/$f.maestro.txt" 2>&1; then st=ok; else st=FALLO; fi
  ADB logcat -d -s BarberiaReads:D | grep -oE 'read [A-Za-z]+ [0-9]+' >"$out/$f.txt" || true
  echo "$f $st $(awk '{s+=$3} END {print s+0}' "$out/$f.txt")"
done
python3 - "$out" $flows <<'PY'
import sys, collections, pathlib
out = pathlib.Path(sys.argv[1]); rows = []
for f in sys.argv[2:]:
    c = collections.Counter()
    for line in (out / f"{f}.txt").read_text().split("\n"):
        if line: _, col, n = line.split(); c[col] += int(n)
    rows.append(f"| {f} | {sum(c.values())} | {', '.join(f'{k} {v}' for k, v in c.most_common())} |")
md = "| Recorrido | Lecturas | Por colección |\n|---|---|---|\n" + "\n".join(rows) + "\n"
(out.parent / "lecturas.md").write_text(md); print(md)
PY
