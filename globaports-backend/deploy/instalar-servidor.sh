#!/usr/bin/env bash
# =============================================================================
# GLOBAPORTS - instalador para un servidor Ubuntu 24.04 / Debian 12 NUEVO.
# Se ejecuta EN EL SERVIDOR, como root. Lo invoca desplegar.sh desde tu PC.
#
# Espera encontrar en /root/gp-subida/:
#     app.jar                       (backend ya compilado)
#     dist/                         (frontend ya compilado)
#     00_instalacion_completa.sql   (base de datos)
#
# Variables opcionales:   DOMINIO=erp.midominio.com  EMAIL=yo@correo.com
# Es seguro ejecutarlo de nuevo: si ya está instalado, solo actualiza el jar y la web.
# =============================================================================
set -euo pipefail

SUBIDA=/root/gp-subida
cd /tmp
DOMINIO="${DOMINIO:-}"
EMAIL="${EMAIL:-}"
ENV_FILE=/etc/globaports.env

[ "$(id -u)" -eq 0 ] || { echo "Ejecute como root (sudo -i)."; exit 1; }
for f in app.jar dist/index.html 00_instalacion_completa.sql 05_optimizacion.sql; do
  [ -e "$SUBIDA/$f" ] || { echo "Falta $SUBIDA/$f"; exit 1; }
done

say() { printf '\n\033[1;32m== %s\033[0m\n' "$*"; }
export DEBIAN_FRONTEND=noninteractive
PRIMERA_VEZ=0
[ -f "$ENV_FILE" ] || PRIMERA_VEZ=1

# ---------------------------------------------------------------- 1. paquetes
say "Instalando paquetes (puede tardar unos minutos)"
apt-get update -y
apt-get install -y openjdk-21-jre-headless postgresql nginx ufw fail2ban unattended-upgrades \
                   apache2-utils certbot python3-certbot-nginx curl openssl

# ---------------------------------------------------------------- 2. memoria extra en servidores chicos
RAM_MB=$(awk '/MemTotal/ {print int($2/1024)}' /proc/meminfo)
if [ "$(swapon --show --noheadings | wc -l)" -eq 0 ] && [ "$RAM_MB" -lt 3000 ]; then
  say "Creando 2 GB de swap (el servidor tiene ${RAM_MB} MB de RAM)"
  fallocate -l 2G /swapfile && chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile
  grep -q '^/swapfile' /etc/fstab || echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi
if   [ "$RAM_MB" -lt 1500 ]; then JAVA_OPTS="-Xms128m -Xmx400m"
elif [ "$RAM_MB" -lt 3000 ]; then JAVA_OPTS="-Xms192m -Xmx768m"
else                              JAVA_OPTS="-Xms256m -Xmx1024m"; fi

# ---------------------------------------------------------------- 3. firewall
say "Firewall (solo SSH, HTTP y HTTPS)"
ufw allow OpenSSH >/dev/null; ufw allow 80/tcp >/dev/null; ufw allow 443/tcp >/dev/null
ufw --force enable >/dev/null
systemctl enable --now fail2ban >/dev/null 2>&1 || true

# ---------------------------------------------------------------- 4. base de datos y claves
if [ "$PRIMERA_VEZ" -eq 1 ]; then
  say "Creando base de datos y claves"
  DB_PASSWORD=$(openssl rand -hex 24)
  JWT_SECRET=$(openssl rand -base64 48 | tr -d '\n')
  ADMIN_PASS="$(openssl rand -hex 7)Aa1"

  runuser -u postgres -- psql -v ON_ERROR_STOP=1 -c "CREATE USER globaports WITH PASSWORD '$DB_PASSWORD';"
  runuser -u postgres -- psql -v ON_ERROR_STOP=1 -c "CREATE DATABASE globaports_db OWNER globaports ENCODING 'UTF8';"
  cp "$SUBIDA/00_instalacion_completa.sql" /tmp/gp-instalacion.sql && chmod 644 /tmp/gp-instalacion.sql   # postgres no puede leer /root
  runuser -u postgres -- psql -v ON_ERROR_STOP=1 -d globaports_db -q -f /tmp/gp-instalacion.sql >/dev/null
  cp "$SUBIDA/05_optimizacion.sql" /tmp/gp-optimizacion.sql && chmod 644 /tmp/gp-optimizacion.sql
  PGOPTIONS="-c client_min_messages=warning" runuser -u postgres -- psql -v ON_ERROR_STOP=1 -d globaports_db -q -f /tmp/gp-optimizacion.sql >/dev/null
  rm -f /tmp/gp-instalacion.sql /tmp/gp-optimizacion.sql
  runuser -u postgres -- psql -v ON_ERROR_STOP=1 -d globaports_db -q -c \
    "GRANT ALL ON ALL TABLES IN SCHEMA public TO globaports; GRANT ALL ON ALL SEQUENCES IN SCHEMA public TO globaports; GRANT ALL ON ALL FUNCTIONS IN SCHEMA public TO globaports; ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON TABLES TO globaports; ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON SEQUENCES TO globaports;"

  # contraseña del administrador: aleatoria (BCrypt $2y$, que Spring acepta)
  HASH=$(htpasswd -bnBC 12 "" "$ADMIN_PASS" | tr -d ':\n')
  runuser -u postgres -- psql -v ON_ERROR_STOP=1 -d globaports_db -q -c \
    "UPDATE usuario_credenciales SET password_hash='$HASH', debe_cambiar_password=false WHERE username='gpizarro';"
  umask 077
  printf 'Usuario: gpizarro\nContraseña: %s\n' "$ADMIN_PASS" > /root/gp-admin-password.txt

  if [ -n "$DOMINIO" ]; then ORIGEN="https://$DOMINIO"; else ORIGEN="http://$(curl -4s ifconfig.me || hostname -I | awk '{print $1}')"; fi
  cat > "$ENV_FILE" <<ENV
SPRING_PROFILES_ACTIVE=prod
DB_URL=jdbc:postgresql://localhost:5432/globaports_db
DB_USER=globaports
DB_PASSWORD=$DB_PASSWORD
JWT_SECRET=$JWT_SECRET
CORS_ORIGINS=$ORIGEN
JAVA_OPTS=$JAVA_OPTS
ENV
  chmod 600 "$ENV_FILE"
  umask 022
else
  say "Instalación existente: se conserva la base de datos y las claves"
fi

# ---------------------------------------------------------------- 5. backend
say "Backend"
id globaports-app >/dev/null 2>&1 || useradd -r -s /usr/sbin/nologin globaports-app
mkdir -p /opt/globaports
install -o globaports-app -g globaports-app -m 644 "$SUBIDA/app.jar" /opt/globaports/app.jar
cat > /etc/systemd/system/globaports.service <<'UNIT'
[Unit]
Description=Globaports backend (Spring Boot)
After=network.target postgresql.service
Requires=postgresql.service

[Service]
User=globaports-app
EnvironmentFile=/etc/globaports.env
ExecStart=/usr/bin/java $JAVA_OPTS -jar /opt/globaports/app.jar --server.address=127.0.0.1 --server.port=8080
Restart=always
RestartSec=5
NoNewPrivileges=true
PrivateTmp=true
ProtectSystem=full
ProtectHome=true

[Install]
WantedBy=multi-user.target
UNIT
systemctl daemon-reload
systemctl enable globaports >/dev/null 2>&1
systemctl restart globaports

# ---------------------------------------------------------------- 6. frontend + nginx
say "Frontend y Nginx"
mkdir -p /var/www/globaports
rm -rf /var/www/globaports/*
cp -r "$SUBIDA"/dist/* /var/www/globaports/
chmod -R a+rX /var/www/globaports

cat > /etc/nginx/conf.d/globaports-limites.conf <<'LIM'
# máximo 10 intentos de login por minuto por IP (frena adivinar contraseñas)
limit_req_zone $binary_remote_addr zone=gp_login:10m rate=10r/m;
LIM

if [ ! -f /etc/nginx/sites-available/globaports ]; then   # en actualizaciones NO se toca (conserva el HTTPS de certbot)
SERVER_NAME="${DOMINIO:-_}"
cat > /etc/nginx/sites-available/globaports <<NGINX
server {
    listen 80 default_server;
    listen [::]:80 default_server;
    server_name $SERVER_NAME;
    root /var/www/globaports;
    index index.html;
    client_max_body_size 5m;

    gzip on;
    gzip_types text/css application/javascript application/json image/svg+xml;

    add_header X-Content-Type-Options nosniff always;
    add_header X-Frame-Options SAMEORIGIN always;
    add_header Referrer-Policy strict-origin-when-cross-origin always;

    location = /api/auth/login {
        limit_req zone=gp_login burst=5 nodelay;
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host \$host;
        proxy_set_header X-Forwarded-For \$remote_addr;
        proxy_set_header X-Forwarded-Proto \$scheme;
    }
    location /api/ {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host \$host;
        proxy_set_header X-Forwarded-For \$remote_addr;
        proxy_set_header X-Forwarded-Proto \$scheme;
        proxy_read_timeout 60s;
    }
    location /assets/ { expires 30d; add_header Cache-Control "public, immutable"; }
    location / { try_files \$uri /index.html; }
}
NGINX
fi
ln -sf /etc/nginx/sites-available/globaports /etc/nginx/sites-enabled/globaports
rm -f /etc/nginx/sites-enabled/default
nginx -t
systemctl enable nginx >/dev/null 2>&1
systemctl reload nginx || systemctl restart nginx

# ---------------------------------------------------------------- 7. respaldos diarios
say "Respaldos diarios de la base de datos"
mkdir -p /var/backups/globaports
cat > /usr/local/bin/gp-backup.sh <<'BAK'
#!/usr/bin/env bash
set -euo pipefail
DEST=/var/backups/globaports
runuser -u postgres -- pg_dump globaports_db | gzip > "$DEST/db_$(date +%F).sql.gz"
find "$DEST" -name 'db_*.sql.gz' -mtime +14 -delete
BAK
chmod 755 /usr/local/bin/gp-backup.sh
echo '0 2 * * * root /usr/local/bin/gp-backup.sh' > /etc/cron.d/globaports-backup

# ---------------------------------------------------------------- 8. HTTPS
if [ -n "$DOMINIO" ]; then
  say "Certificado HTTPS para $DOMINIO"
  if [ -n "$EMAIL" ]; then MAIL_OPT="-m $EMAIL"; else MAIL_OPT="--register-unsafely-without-email"; fi
  certbot --nginx -d "$DOMINIO" --non-interactive --agree-tos $MAIL_OPT --redirect \
    || echo "AVISO: no se pudo emitir el certificado. Revise que $DOMINIO apunte a la IP de este servidor y ejecute: certbot --nginx -d $DOMINIO"
fi

# ---------------------------------------------------------------- 9. verificación
say "Verificando"
for _ in $(seq 1 40); do
  CODIGO=$(curl -s -o /dev/null -w '%{http_code}' http://127.0.0.1:8080/api/pedidos || true)
  [ "$CODIGO" = "401" ] && break
  sleep 3
done
if [ "$CODIGO" = "401" ]; then echo "Backend OK (responde 401 sin sesión, como debe)."
else echo "ATENCIÓN: el backend no respondió. Revise:  journalctl -u globaports -n 80 --no-pager"; fi
WEB=$(curl -s -o /dev/null -w '%{http_code}' http://127.0.0.1/ || true)
echo "Web: HTTP $WEB"

echo
echo "=========================================================="
if [ "$PRIMERA_VEZ" -eq 1 ]; then
  echo " INSTALACIÓN TERMINADA"
  if [ -n "$DOMINIO" ]; then echo " Dirección : https://$DOMINIO"; else echo " Dirección : http://IP-DEL-SERVIDOR"; fi
  echo " Usuario   : gpizarro"
  echo " Contraseña: $(sed -n 's/^Contraseña: //p' /root/gp-admin-password.txt)"
  echo " (guardada en /root/gp-admin-password.txt; anótela y bórrela después)"
else
  echo " ACTUALIZACIÓN TERMINADA"
fi
echo "=========================================================="
