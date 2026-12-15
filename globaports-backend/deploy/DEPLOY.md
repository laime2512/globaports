# Globaports ERP — Puesta en producción (Linux)

## 1. Dónde alojarlo (precios a verificar al registrarse)
| Proveedor | Plan recomendado | Precio aprox. | Notas |
|---|---|---|---|
| Hetzner | CX23 (2 vCPU / 4 GB) | ~€6/mes + IVA | Muy barato; solo datacenters en Europa/EE.UU. |
| DigitalOcean | 2 GB (1 vCPU) | $12/mes | Suele dar crédito de prueba; verifique la oferta vigente |
| Vultr | 2 GB | $10/mes | Región São Paulo/Santiago (menor latencia) |
| Linode/Akamai | 2 GB | ~$12/mes | Región São Paulo; crédito de prueba variable |

Mínimo práctico: **2 GB de RAM** (Spring Boot + PostgreSQL). Los créditos de prueba cambian: confirme en la web del proveedor.
Elija **Ubuntu 24.04 LTS**, agregue su llave SSH (o contraseña root) y anote la IP.

## 2. Instalar (primera vez)
En su PC (Git Bash/MSYS2), con JDK 21+, Maven, Node 20+, ssh y scp:
```bash
cd globaports-backend/deploy
./desplegar.sh root@IP_DEL_SERVIDOR                       # sin dominio: queda en http://IP
./desplegar.sh root@IP_DEL_SERVIDOR erp.midominio.com yo@correo.com   # con HTTPS (el dominio debe apuntar ya a la IP)
```
El instalador crea: PostgreSQL, usuario/base `globaports`, servicio systemd, Nginx (proxy `/api` + SPA), firewall ufw, fail2ban,
límite de intentos de login, respaldo diario (`/var/backups/globaports`) y HTTPS con certbot. Al final muestra las claves generadas.
Las contraseñas de BD/JWT se generan en el servidor; **no se guardan en el proyecto**.

## 3. Primer ingreso
Usuario inicial `gpizarro` (contraseña mostrada por el instalador). Cámbiela de inmediato; los usuarios semilla `Globaports2026*` deben cambiarse o suspenderse.

## 4. Actualizar
Vuelva a ejecutar el mismo `./desplegar.sh ...`: recompila, sube y reinicia sin tocar la base de datos.

## 5. Respaldos
Diario por cron. Restaurar (en el servidor): `./restaurar-respaldo.sh /var/backups/globaports/ARCHIVO.sql.gz`. Descargue copias periódicas fuera del servidor (`scp`).

## 6. Problemas comunes
- `journalctl -u globaports -n 100` — log del backend.
- `systemctl status globaports nginx postgresql`.
- HTTPS falla: el dominio aún no apunta a la IP (revise el DNS) o el puerto 80/443 está bloqueado.
- Sin memoria: el instalador crea swap; use plan de 2 GB o más.

## 7. Base de datos: optimización y limpieza (scripts en `db/`)
- `05_optimizacion.sql` — idempotente, no toca datos: zona horaria La Paz, lógica de saldo vigente, índices útiles, quita redundantes y tablas heredadas. El instalador ya lo aplica.
- `06_limpiar_pedidos.sql` — BORRA pedidos, cotizaciones, pagos, bitácora y clientes y reinicia la numeración; conserva usuarios, roles, permisos y catálogo. Haga respaldo antes.
  Local (Windows): `psql -U postgres -d globaports_db -f 05_optimizacion.sql` y luego `-f 06_limpiar_pedidos.sql`.
- Para respaldar/trasladar entre equipos use formato texto: `pg_dump -U postgres -Fp globaports_db > respaldo.sql` (el formato binario se daña al subirlo a un chat o correo).
