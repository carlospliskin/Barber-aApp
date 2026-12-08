#!/usr/bin/env bash
# L2: crea la llave de subida de Play FUERA del repo y llena keystore.properties (en .gitignore).
# La contraseña la escribes tú aquí; no se muestra ni se guarda en el historial.
# (keytool en español truena al listar las huellas: por eso -J-Duser.language=en.)
# Uso: scripts/crear-llave.sh [ruta.jks]   (por defecto ~/keys/barberia-upload.jks)
set -euo pipefail
cd "$(dirname "$0")/.."

JKS="${1:-$HOME/keys/barberia-upload.jks}"
ALIAS="upload"

if [[ -e "$JKS" ]]; then
  echo "Ya existe $JKS; no la sobrescribo. Bórrala tú o pasa otra ruta." >&2
  exit 1
fi
if [[ -e keystore.properties ]]; then
  echo "Ya existe keystore.properties; no lo sobrescribo." >&2
  exit 1
fi

# En la Mac pide la contraseña en una ventana (oculta); si no hay ventana, en la terminal.
ventana() {
  osascript -e "text returned of (display dialog \"$1\" default answer \"\" with hidden answer with title \"Llave de subida\")" 2>/dev/null
}
if [[ "$(uname)" == "Darwin" ]] && PASS="$(ventana 'Contraseña para la llave (mín. 6 caracteres):')"; then
  PASS2="$(ventana 'Repítela:')" || { echo "Cancelado." >&2; exit 1; }
else
  read -r -s -p "Contraseña para la llave (mín. 6 caracteres): " PASS; echo
  read -r -s -p "Repítela: " PASS2; echo
fi
[[ "$PASS" == "$PASS2" ]] || { echo "No coinciden." >&2; exit 1; }
[[ ${#PASS} -ge 6 ]] || { echo "Muy corta." >&2; exit 1; }

mkdir -p "$(dirname "$JKS")"
chmod 700 "$(dirname "$JKS")"

# La contraseña va por variable de entorno, no por la línea de comandos (no sale en `ps`).
STOREPASS="$PASS" keytool -genkeypair -keystore "$JKS" -alias "$ALIAS" \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -storepass:env STOREPASS -keypass:env STOREPASS \
  -dname "CN=BarberiaShop, O=Ordo Sistemas, C=MX" >/dev/null
chmod 600 "$JKS"

umask 077
cat > keystore.properties <<EOF
storeFile=$JKS
storePassword=$PASS
keyAlias=$ALIAS
keyPassword=$PASS
EOF

echo "Listo: $JKS y keystore.properties."
echo "Huellas (regístralas en Firebase → Configuración → tu app Android):"
STOREPASS="$PASS" keytool -J-Duser.language=en -list -v -keystore "$JKS" -alias "$ALIAS" -storepass:env STOREPASS | grep -E "SHA1:|SHA256:"
echo "Respalda el .jks y la contraseña en dos lugares (p. ej. gestor de contraseñas + USB)."
