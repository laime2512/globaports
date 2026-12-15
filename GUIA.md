# Guía del sistema Globaports (cómo funciona, paso a paso)

## 1. Las tres piezas
```
Navegador (Vue, puerto 5173) --/api--> Spring Boot (puerto 8080) --SQL--> PostgreSQL
```
- **Vue** solo muestra pantallas y manda/recibe JSON. No decide nada importante.
- **Spring Boot** valida, calcula precios, controla permisos y estados. *Toda regla de negocio vive aquí.*
- **PostgreSQL** guarda los datos y tiene triggers que mantienen `total_pagado` y las fechas de hitos.

Regla de oro: si una regla solo está en Vue, un usuario avanzado puede saltársela. Por eso el límite de pago existe en **los dos** lados (ver sección 6).

## 2. Inicio de sesión (la base de todo)
1. `LoginView.vue` llama `auth.login(usuario, clave)` → `stores/auth.js` hace `POST /api/auth/login`.
2. El backend (`AuthService`) compara la clave con el hash BCrypt y devuelve un **token JWT** + `sesion` (usuario, `menus`, `permisos`).
3. `auth.js` guarda token y sesión en `localStorage`.
4. `api/http.js` tiene un *interceptor* que agrega `Authorization: Bearer <token>` a **cada** petición.
5. Si el backend responde 401, el interceptor borra la sesión y manda a `/login`.

Resaltado:
- **Menú dinámico**: `LayoutView.vue` dibuja `auth.menus` (vienen del rol). Si a un rol le quitas un menú, desaparece.
- **Permisos**: `router/index.js` (`beforeEach`) bloquea rutas según `meta.permiso`; el backend lo vuelve a verificar con `@PreAuthorize("hasAuthority('...')")`.

## 3. El flujo de un pedido (lo que se parece a tu Excel)
```
Cotizador → COTIZACION → Planilla (confirmar) → "Convertir en pedido" → INGRESO
 → EN_PRODUCCION → CONTROL_CALIDAD → LISTO_ENTREGA → ENTREGADO   (ANULADO desde varios)
```
| Paso | Pantalla | Endpoint |
|---|---|---|
| Armar la cotización | `CotizadorView.vue` | `POST /api/pedidos` |
| Imprimir al cliente | `CotizacionPrint.vue` | `GET /api/pedidos/{id}` |
| Confirmar medidas | `PlanillaView.vue` | `PUT /api/pedidos/{id}/planilla` |
| Cambiar de estado | `PedidoDetalleView.vue` | `PATCH /api/pedidos/{id}/estado` |
| Cobrar | modal de pago | `POST /api/pagos` |

### 3.1 El cotizador y el precio (la parte clave)
Cada fila calcula con `utils/pricing.js` (copia exacta de `PedidoCalculadora.java`):
```
medida = alto*ancho*cant        (m²)   | marco: (alto*2+ancho)*cant (ml)
línea  = precioMedida*medida − soloHoja + (barniz + instalación)
total  = redondeo?(suma + comisión)
```
- Vue calcula **solo para mostrar en vivo**. Al guardar, el backend **recalcula todo** (`PedidoService.recalcular`) y su resultado es el que vale.
- Las casillas se desactivan si la tarifa es 0 (`:disabled="!(tarifaBarniz(...) > 0)"`), igual que tu macro de Excel.
- Medidas: Vue las digita en metros y las convierte a cm (`metrosACm`) porque la BD guarda cm.

### 3.2 Estados y permisos
`EstadoPedido.java` define qué transición es válida (`puedePasarA`) y qué permiso pide (`permisoRequerido`). El detalle del pedido devuelve `accionesDisponibles` y Vue solo pinta esos botones.
Resaltado: **convertir en pedido exige planilla confirmada** (`PedidoService.cambiarEstado`, caso `INGRESO`).

### 3.3 Pagos
`PagoService.registrar` bloquea el pedido (`FOR UPDATE`), valida y guarda. El **trigger** `trg_sync_pagos_pedido` recalcula `total_pagado` y `estado_pago` (PENDIENTE/PARCIAL/PAGADO). Java nunca suma pagos a mano.

## 4. Los demás módulos
- **Producción** (`ProduccionService`): 6 etapas por pedido, en orden. No puedes iniciar una etapa si la anterior no está completada.
- **Caja / Reportes / Auditoría / Dashboard** (`ConsultaService`): solo lectura; consultan las vistas SQL `vw_reporte_*` con `JdbcTemplate`.
- **Usuarios y roles** (`UsuarioAdminService`): crea usuarios con clave BCrypt (`debe_cambiar_password = TRUE`) y reemplaza permisos/menús de un rol.

## 5. Dónde tocar para cambiar el ESTILO
Usas **Bootstrap 5**; hay tres niveles, del más fácil al más profundo:
1. **Clases en las plantillas** (`.vue`): `btn-primary`, `text-bg-success`, `card`, `fs-4`, `gap-2`, `row/col-md-6`… Cambia `btn-primary` por `btn-success` y listo.
2. **`src/style.css`** (tu hoja propia, se carga después de Bootstrap y gana):
   - `body { background: #f4f6f9; }` → color de fondo.
   - `.sidebar { background: #1f2a37; }` → color del menú lateral (`.sidebar .nav-link` son sus enlaces).
   - `.hoja { ... }` y `@media print { ... }` → aspecto de **cotización/planilla impresas**.
3. **Colores de marca de Bootstrap**: en `style.css` agrega
   ```css
   :root { --bs-primary: #0d6e6e; --bs-primary-rgb: 13,110,110; }
   .btn-primary { --bs-btn-bg: #0d6e6e; --bs-btn-border-color: #0d6e6e; --bs-btn-hover-bg: #0a5858; }
   ```
- Logo/nombre: `LayoutView.vue` (menú) y `CotizacionPrint.vue` (`<h1>GLOBAPORTS</h1>`).
- Iconos: <https://icons.getbootstrap.com> (clase `bi bi-nombre`).
- Mientras `npm run dev` corre, los cambios se ven al guardar.

## 6. Límite de pago (cambio nuevo)
**Backend** (`PagoService`, ya existía): si `monto > saldo` lanza *"supera el saldo pendiente"*; la BD además tiene el CHECK `total_pagado <= total_pedido`.

**Frontend** (`PedidoDetalleView.vue`), ahora evita el error antes de enviar:
```js
const saldo   = computed(() => Math.max(Number(p.value?.saldoPendiente) || 0, 0))
const excede  = computed(() => montoNum.value > saldo.value + 0.001)
const pagoValido = computed(() => montoNum.value > 0 && !excede.value && (!exigeReferencia.value || referencia != ''))
```
- El campo tiene `:max="saldo"`, borde rojo y mensaje si se pasa.
- Botón **Saldo** rellena el monto con lo que falta.
- **Registrar** queda deshabilitado si el pago no es válido; la referencia es obligatoria para métodos distintos de efectivo (igual que el backend).
- El botón "Registrar pago" desaparece si el saldo es 0.
- Si el servidor rechaza, el error se muestra **dentro** del modal (antes se cerraba y el aviso quedaba oculto).
