# Globaports ERP — Frontend (Vue 3 + Vite + Pinia + Bootstrap 5)

## Puesta en marcha
1. Backend corriendo en `http://localhost:8080` (con los parches SQL 02 y 03 aplicados).
2. En esta carpeta:
   ```
   npm install
   npm run dev
   ```
3. Abrir http://localhost:5173 e ingresar (p. ej. `nramos` / `Globaports2026*`).

`npm run dev` reenvía `/api` al backend (ver `vite.config.js`; otro destino con `VITE_API_TARGET`).
`npm run build` genera `dist/`. `npm test` valida el cálculo de precios contra el ejemplo del Excel (7585 / 7586 / 7590).

## Flujo
Pedidos → **Nueva cotización** (Cotizador) → Cotización imprimible para el cliente → **Planilla** (medidas finales en cm, confirmar) → **Convertir en pedido** → pagos y estados.
Menú lateral según el rol (viene del login). Las secciones sin pantalla muestran "en construcción".
# globaports
# globaports
# globaports
# globaports
# globaports
