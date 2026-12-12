#!/usr/bin/env bash
# Emuladores de pruebas de Barbería: hasta 3 teléfonos CON ventana (cliente, dueño y barbero).
#
# - Se registran en un servidor adb PRIVADO (puerto 5038), no en el de Android Studio (5037), y usan
#   puertos fuera del rango que este escanea: no se mezclan con los emuladores de otros proyectos.
# - Cada uno es un AVD propio, así guarda su sesión (cuenta) entre reinicios.
#
# Uso: scripts/test-emulator.sh ver [cliente|dueno|barbero|todos]   (por defecto: cliente)
#      scripts/test-emulator.sh start [...]   igual pero sin ventana (CI local / tests)
#      scripts/test-emulator.sh stop [cliente|dueno|barbero|todos]   (por defecto: todos)
#      scripts/test-emulator.sh status
# Serial: cliente emulator-5700 · dueño emulator-5702 · barbero emulator-5704
#      adb -P 5038 -s emulator-5700 ...   (android-tests.sh usa el del cliente)
set -euo pipefail
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
ADB="$SDK/platform-tools/adb"
PORT=5038 # servidor adb privado
adb_p() { "$ADB" -P "$PORT" "$@"; }

# rol → AVD y puerto de consola (adb = consola + 1)
avd_of() { case "$1" in cliente) echo "${AVD:-Medium_Phone_API_36.0}" ;; dueno) echo Barberia_Dueno ;; barbero) echo Barberia_Barbero ;; esac; }
port_of() { case "$1" in cliente) echo 5700 ;; dueno) echo 5702 ;; barbero) echo 5704 ;; esac; }

# EMU-1: la pantalla con la GPU de la Mac (antes SwiftShader: dibujaba con el CPU, iba lento y perdía teclas),
# 4 núcleos y arranque rápido (guarda el estado al apagar: abre en segundos, no un arranque en frío).
# Para volver a lo de antes: EMU_GPU=swiftshader_indirect EMU_CORES=2 EMU_SNAPSHOT=0 scripts/test-emulator.sh ver ...
EMU_GPU="${EMU_GPU:-host}"
EMU_CORES="${EMU_CORES:-4}"
EMU_SNAPSHOT="${EMU_SNAPSHOT:-1}"
roles() {
  case "${1:-}" in
    todos) echo cliente dueno barbero ;;
    cliente|dueno|barbero) echo "$1" ;;
    *) echo "$2" ;;
  esac
}

boot() { # rol, con_ventana
  local rol=$1 p serial win=() snap=()
  p=$(port_of "$rol"); serial="emulator-$p"
  [ "$2" = no ] && win=(-no-window)
  [ "$EMU_SNAPSHOT" = 1 ] || snap=(-no-snapshot-save)
  if adb_p -s "$serial" get-state >/dev/null 2>&1; then echo "Ya está encendido: $rol ($serial)"; return; fi
  ANDROID_ADB_SERVER_PORT=$PORT nohup "$SDK/emulator/emulator" -avd "$(avd_of "$rol")" -ports "$p,$((p + 1))" \
    ${win[@]+"${win[@]}"} -gpu "$EMU_GPU" -cores "$EMU_CORES" -memory 2048 -no-boot-anim -no-audio ${snap[@]+"${snap[@]}"} \
    >/dev/null 2>&1 &
}

wait_boot() {
  local serial="emulator-$(port_of "$1")"
  until [ "$(adb_p -s "$serial" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; do sleep 3; done
  echo "Listo: $1 ($serial)"
}

case "${1:-status}" in
  start|ver)
    adb_p start-server >/dev/null 2>&1
    win=si; [ "$1" = start ] && win=no
    sel=$(roles "${2:-}" cliente)
    for r in $sel; do boot "$r" "$win"; done
    for r in $sel; do wait_boot "$r"; done
    ;;
  stop)
    for r in $(roles "${2:-}" "cliente dueno barbero"); do
      adb_p -s "emulator-$(port_of "$r")" emu kill >/dev/null 2>&1 && echo "Apagado: $r" || true
    done
    ;;
  status)
    adb_p devices
    ;;
  *) echo "Uso: $0 ver|start [cliente|dueno|barbero|todos] · stop [rol|todos] · status"; exit 1 ;;
esac
