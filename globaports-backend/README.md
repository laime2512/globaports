# Globaports ERP — Backend (Spring Boot 3.4.1 · Java 21 · PostgreSQL 17)

## 1. Puesta en marcha (Windows 10 + VS Code)

1. **Base de datos** (pgAdmin → Query Tool sobre `globaports_db`), en este orden:
   1. `globaports_v3_completo.sql` (el que ya ejecutaste)
   3. `db/03_modelo_excel.sql` (**nuevo, obligatorio**: modelo de precios del Excel — m²/ml, solo hoja, barnizado/instalación por zona, comisión, redondeo, planilla; desactiva el catálogo de prueba CAT-001..007 y carga 30 ítems con los precios del Excel). Idempotente.
   2. `db/02_parche_v3_1.sql` (**nuevo, obligatorio**: correlativos, restricción anti-sobrepago, índices y el hash de contraseñas correcto). Es idempotente.
2. **Variables de entorno** (PowerShell, en la misma terminal donde ejecutarás Maven):
   ```powershell
   $env:DB_PASSWORD = "tu_password_postgres"
   # opcional en desarrollo; OBLIGATORIO en producción (mín. 32 caracteres):
   $env:JWT_SECRET  = "una-clave-larga-y-aleatoria-de-al-menos-32-caracteres"
   ```
3. **Pruebas y arranque**:
   ```powershell
   mvn clean test
   mvn spring-boot:run
   ```
4. Abre `http/requests.http` en VS Code (extensión *REST Client*) y prueba los endpoints.
   Usuarios de prueba (clave `Globaports2026*`): `gpizarro` (ADMIN), `nramos` (VENTAS), `cmendoza` / `rvargas` (JEFE_PLANTA), `lfernandez` (INVENTARIO).

> Si al arrancar ves `Schema-validation: missing table [correlativos]`, falta ejecutar el parche del paso 1.2.

## 2. Endpoints

| Método | Ruta | Permiso | Notas |
|---|---|---|---|
| POST | `/api/auth/login` | público | Devuelve token + menús + permisos |
| GET | `/api/auth/me` | autenticado | Sesión vigente (refresca menús/permisos) |
| POST | `/api/auth/password` | autenticado | Cambio de contraseña |
| GET | `/api/catalogo` | `CATALOGO_VER` | Costos de producción solo con `REPORTE_VER`/`CATALOGO_EDITAR` |
| GET/POST/PUT | `/api/clientes[/{id}]` | `CLIENTE_GESTIONAR` (lectura también `PEDIDO_CREAR`) | `?q=` busca por nombre, CI/NIT, celular |
| GET | `/api/pedidos` | `PEDIDO_VER_TODOS` o `_PROPIOS` | Paginado; filtros `estado`, `tipo`, `q` |
| GET | `/api/pedidos/{id}` | idem | Incluye `accionesDisponibles` para el usuario |
| POST | `/api/pedidos` | `PEDIDO_CREAR` | `tipoDocumento`: PEDIDO o COTIZACION; adelanto inicial opcional |
| POST | `/api/pedidos/{id}/convertir` | `PEDIDO_CREAR` | Cotización → pedido |
| PATCH | `/api/pedidos/{id}/estado` | según estado destino | Máquina de estados validada |
| GET | `/api/pedidos/{id}/bitacora` · `/pagos` | ver pedidos | |
| POST | `/api/pagos` | `PAGO_REGISTRAR` | Devuelve recibo + saldo actualizado |
| POST | `/api/pagos/{id}/anular` | `PAGO_ANULAR` | Requiere motivo |

Errores: JSON estándar RFC 7807 (`ProblemDetail`) con 400 (validación, con detalle por campo), 401, 403, 404, 409, 422 (regla de negocio), 423 (cuenta bloqueada).

## 3. Qué se corrigió respecto a la versión original

### Bugs que impedían que funcionara
- **El hash BCrypt del SQL no corresponde a `Globaports2026*`** → el login siempre fallaba. El parche lo reemplaza (y hay un test que lo comprueba).
- **El bloqueo por intentos fallidos nunca se guardaba**: `login` era `@Transactional` y lanzaba `RuntimeException`, así que se hacía *rollback* del contador. Ahora usa `noRollbackFor`.
- **`PermisoRepository extends JpaRepository<ModuloMenu>`** (repositorio de la entidad equivocada) y la entidad `Permiso` listada pero nunca escrita. Ahora `Rol` mapea `rol_permisos` / `rol_menus` con `@ManyToMany`, sin SQL nativo.
- **Todo error era HTTP 500** (`RuntimeException`). Ahora hay manejador global con los códigos correctos.
- **Área mal calculada**: redondeaba por unidad antes de multiplicar por cantidad (10 puertas daban 17.90 m² en vez de 17.85, como el seed).
- **`Pedido.saveAndFlush` con ID asignado** hacía `merge` (SELECT extra y devolvía otra instancia). Ahora `persist`.
- **Hibernate podía pisar `total_pagado`/`estado_pago`** con valores viejos (los mantiene un trigger). Ahora son `updatable=false` + `@DynamicUpdate`.
- `@Data` de Lombok en entidades con relaciones bidireccionales (`hashCode`/`toString` recursivos) → `@Getter/@Setter`.

### Seguridad
- **Cualquier usuario autenticado podía leer cualquier pedido, su bitácora y sus pagos** (IDOR). Ahora se aplica `PEDIDO_VER_TODOS` / `PEDIDO_VER_PROPIOS` en todos los accesos.
- **Se exponían entidades JPA completas** (CI, email del vendedor, **costos de producción y margen** del catálogo a todos los roles). Ahora hay DTOs y los costos solo se envían con permiso.
- **El cambio de estado solo validaba 4 estados**: cualquiera podía poner cualquier estado (p. ej. saltar de INGRESO a ENTREGADO). Ahora hay una **máquina de estados** (`EstadoPedido`) con transiciones y permiso por estado.
- Entrega con saldo pendiente solo por ADMIN (como antes), pero sin riesgo de `NullPointerException`.
- JWT: clave obligatoria ≥ 32 caracteres desde variable de entorno (ya no está en el repositorio), claims tipados, filtro que no se registra dos veces, respuestas 401/403 en JSON, anti-enumeración de usuarios (tiempo de respuesta constante), bloqueo vencido se reinicia.
- Entrada validada con Bean Validation (cantidades, dimensiones, montos con 2 decimales, enums). `POST /clientes` ya no acepta la entidad cruda (mass-assignment).

### Integridad y concurrencia
- **Pagos concurrentes**: el pedido se bloquea (`SELECT … FOR UPDATE`) antes de validar el saldo, y la BD tiene un `CHECK` que impide sobrepagos aunque falle la app.
- **Códigos correlativos** `PED-2026-0001`, `REC-…`, `BIT-…`, `COT-…` (antes `UUID.substring(0,5)`: feos y con riesgo de colisión). Probado con 2 sesiones concurrentes sin duplicados; se revierten si falla la transacción.
- Pagos: no se aceptan en cotizaciones/anulados, referencia obligatoria si no es efectivo, tipo de pago correcto (pago total único = `SALDO_FINAL`), **anulación de recibos** con motivo (el trigger recalcula el saldo).
- Pedidos: valida cliente/ítems activos, descuento ≤ subtotal, dirección si hay envío, fecha de entrega no pasada (si no se envía, se calcula con el tiempo de producción del catálogo), cotizaciones con fecha de validez, anulación con motivo y sin pagos vigentes.
- Se mapean las columnas que faltaban: `espesor_hoja_mm`, `incluye_cerradura`, `detalle_herrajes`, `notas_tecnicas_taller`, `fecha_validez_cotizacion`, `motivo_anulacion`, `telefono_alternativo`, `requiere_fabricacion`.

### Rendimiento / calidad
- CORS: el original funcionaba solo porque el bean se llamaba `corsFilter` (Spring Security lo detecta por nombre); ahora es un `CorsConfigurationSource` explícito, que es la forma documentada y con orígenes configurables.
- `open-in-view: false`, relaciones `LAZY` con `@EntityGraph` (sin N+1), listados paginados con tope de 100, índices en las FK faltantes.
- Configuración por variables de entorno y perfiles (`dev` por defecto, `prod` con `SPRING_PROFILES_ACTIVE=prod`).
- Tests unitarios: máquina de estados, cálculo de precios/áreas (con los valores del seed), JWT (válido, manipulado, expirado, clave corta) y hash de contraseñas.

## 4. Decisiones de negocio que debes confirmar
1. **Precio por unidad vs. por m²**: las categorías de puertas dicen `unidad_cobro = m2`, pero los datos de ejemplo (y el código) cobran **por unidad**. Se mantuvo por unidad (coincide con el seed). Si en realidad es por m², cambia `PedidoCalculadora.precioUnitario`.
2. **Adelanto mínimo para producción**: `app.negocio.porcentaje-adelanto-produccion` (0 = no se exige). Ej.: `30` exige 30 % pagado para pasar a EN_PRODUCCION.
3. **Pedido ENTREGADO con saldo**: solo ADMIN puede. ¿Debería ser un permiso propio?
4. Una cotización convertida **conserva su código `COT-…`** (los pedidos referencian el ID como llave foránea).

## 5. Pendiente (siguientes iteraciones)
- Edición de pedidos en INGRESO (`PEDIDO_EDITAR_INGRESO`), devoluciones (`DEVOLUCION`).
- Reportes (`vw_reporte_general_pedidos`, `vw_reporte_recaudacion_pagos`) y administración de usuarios/roles.
- Migraciones con Flyway y tests de integración con Testcontainers.
- Token de refresco / revocación (hoy un token vive 8 h aunque se suspenda al usuario).

## 6. Despliegue y mantenimiento de la BD
Ver `deploy/DEPLOY.md` (instalador `deploy/instalar-servidor.sh`, despliegue `deploy/desplegar.sh`, base de datos `db/00_instalacion_completa.sql`).
