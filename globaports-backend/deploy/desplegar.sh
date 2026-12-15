#!/usr/bin/env bash
# =============================================================================
# GLOBAPORTS - despliegue desde TU PC (Git Bash / MSYS2 / Linux / Mac).
# Compila backend y frontend, los sube al servidor y ejecuta el instalador.
#
#   Uso:   ./desplegar.sh root@IP_DEL_SERVIDOR [dominio] [correo]
#   Ej.:   ./desplegar.sh root@203.0.113.10 erp.miempresa.com yo@correo.com
#
# La 1.ª vez instala todo (base de datos, Nginx, HTTPS...). Las siguientes solo actualiza.
# Requisitos en tu PC: JDK 21+, Maven, Node 20+, y los comandos ssh y scp.
# Estructura esperada (carpetas hermanas):
#       globaports-backend/deploy/desplegar.sh   <- este archivo
#       globaports-frontend/
# Si el frontend está en otra ruta:  FRONTEND_DIR=/ruta/globaports-frontend ./desplegar.sh ...
# =============================================================================
set -euo pipefail

SERVIDOR="${1:?Uso: ./desplegar.sh root@IP [dominio] [correo]}"
DOMINIO="${2:-}"
EMAIL="${3:-}"
AQUI="$(cd "$(dirname "$0")" && pwd)"
BACK="$(cd "$AQUI/.." && pwd)"
FRONT="${FRONTEND_DIR:-$BACK/../globaports-frontend}"

[ -f "$FRONT/package.json" ] || { echo "No encuentro el frontend en $FRONT (use FRONTEND_DIR=...)"; exit 1; }
for c in mvn npm ssh scp; do command -v "$c" >/dev/null || { echo "Falta el comando: $c"; exit 1; }; done

echo "== 1/4 Compilando el backend"
( cd "$BACK" && mvn -q -DskipTests clean package )
JAR=""
for f in "$BACK"/target/globaports-backend-*.jar; do
  case "$f" in *.original) ;; *) JAR="$f"; break ;; esac
done
[ -n "$JAR" ] || { echo "No se generó el .jar"; exit 1; }
echo "   $JAR"

echo "== 2/4 Compilando el frontend"
( cd "$FRONT" && { npm ci || npm install; } && npm run build )

echo "== 3/4 Subiendo al servidor $SERVIDOR"
ssh "$SERVIDOR" 'rm -rf /root/gp-subida && mkdir -p /root/gp-subida/dist'
scp "$JAR" "$SERVIDOR:/root/gp-subida/app.jar"
scp -r "$FRONT/dist/." "$SERVIDOR:/root/gp-subida/dist/"
scp "$BACK/db/00_instalacion_completa.sql" "$BACK/db/05_optimizacion.sql" "$AQUI/instalar-servidor.sh" "$SERVIDOR:/root/gp-subida/"

echo "== 4/4 Instalando / actualizando en el servidor"
ssh -t "$SERVIDOR" "DOMINIO='$DOMINIO' EMAIL='$EMAIL' bash /root/gp-subida/instalar-servidor.sh"
