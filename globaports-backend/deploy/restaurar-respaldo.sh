#!/usr/bin/env bash
# Restaura un respaldo diario (EN EL SERVIDOR, como root):
#   ./restaurar-respaldo.sh /var/backups/globaports/db_2026-12-08.sql.gz
# ATENCIÓN: reemplaza TODOS los datos actuales por los del respaldo.
set -euo pipefail
ARCH="${1:?Indique el archivo .sql.gz a restaurar}"
[ -f "$ARCH" ] || { echo "No existe $ARCH"; exit 1; }
cd /tmp
read -r -p "Esto BORRA los datos actuales y carga $ARCH. Escriba SI para continuar: " R
[ "$R" = "SI" ] || { echo "Cancelado."; exit 1; }
systemctl stop globaports
runuser -u postgres -- pg_dump globaports_db | gzip > "/var/backups/globaports/antes_de_restaurar_$(date +%F_%H%M).sql.gz"
runuser -u postgres -- psql -v ON_ERROR_STOP=1 -c "DROP DATABASE globaports_db;" -c "CREATE DATABASE globaports_db OWNER globaports ENCODING 'UTF8';"
gunzip -c "$ARCH" > /tmp/gp-restaurar.sql && chmod 644 /tmp/gp-restaurar.sql
runuser -u postgres -- psql -v ON_ERROR_STOP=1 -q -d globaports_db -f /tmp/gp-restaurar.sql >/dev/null
rm -f /tmp/gp-restaurar.sql
runuser -u postgres -- psql -d globaports_db -q -c "GRANT ALL ON ALL TABLES IN SCHEMA public TO globaports; GRANT ALL ON ALL SEQUENCES IN SCHEMA public TO globaports; GRANT ALL ON ALL FUNCTIONS IN SCHEMA public TO globaports;"
systemctl start globaports
echo "Restaurado. Se guardó una copia previa en /var/backups/globaports/antes_de_restaurar_*.sql.gz"
