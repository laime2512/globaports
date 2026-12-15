<script setup>
import { ref, computed, onMounted } from 'vue'
import http, { mensajeError } from '../api/http'
import { bs } from '../utils/format'
import { useAuth } from '../stores/auth'

const auth = useAuth()
const puedeEditar = auth.tiene('CATALOGO_EDITAR')
const tab = ref('items')
const items = ref([]), categorias = ref([]), error = ref(''), ok = ref('')
const q = ref(''), verInactivos = ref(false)

// formulario de ítem
const form = ref(null), esNuevo = ref(false), autoFactura = ref(true)
// tarifas
const tarifa = ref(null)

async function cargar() {
  try {
    items.value = (await http.get(puedeEditar ? '/catalogo/todos' : '/catalogo')).data
    categorias.value = (await http.get('/catalogo/categorias')).data
  } catch (e) { error.value = mensajeError(e) }
}
onMounted(cargar)

const filtrados = computed(() => items.value.filter((i) =>
  (verInactivos.value || (i.estado || 'ACTIVO') === 'ACTIVO') &&
  (!q.value || (i.codigoItem + ' ' + i.especificacion + ' ' + i.categoriaCodigo).toLowerCase().includes(q.value.toLowerCase()))))

function nuevo() {
  form.value = { codigoItem: '', categoriaCodigo: categorias.value[0]?.codigo || '', especificacion: '', descripcion: '', precioBase: '', precioConFactura: '', costoProduccionEst: 0, tiempoEstProdDias: 3 }
  esNuevo.value = true; autoFactura.value = true; error.value = ''; ok.value = ''
}
function editar(i) {
  form.value = { codigoItem: i.codigoItem, categoriaCodigo: i.categoriaCodigo, especificacion: i.especificacion, descripcion: i.descripcion || '',
    precioBase: i.precioBase, precioConFactura: i.precioConFactura, costoProduccionEst: i.costoProduccionEst ?? 0, tiempoEstProdDias: i.tiempoEstProdDias }
  esNuevo.value = false
  autoFactura.value = Math.abs(Number(i.precioBase) * 1.13 - Number(i.precioConFactura)) < 0.01
  error.value = ''; ok.value = ''
}
const facturaCalculada = computed(() => form.value ? (Math.round(Number(form.value.precioBase || 0) * 113) / 100).toFixed(2) : '')
async function guardar() {
  error.value = ''
  const f = form.value
  const body = { ...f, precioBase: Number(f.precioBase), costoProduccionEst: Number(f.costoProduccionEst) || 0,
    tiempoEstProdDias: Number(f.tiempoEstProdDias) || 3, precioConFactura: autoFactura.value ? null : Number(f.precioConFactura) }
  try {
    if (esNuevo.value) await http.post('/catalogo', body)
    else await http.put('/catalogo/' + f.codigoItem, body)
    form.value = null; ok.value = 'Ítem guardado'; await cargar()
  } catch (e) { error.value = mensajeError(e) }
}
async function estado(i, e) {
  error.value = ''
  try { await http.patch(`/catalogo/${i.codigoItem}/estado`, { estado: e }); await cargar() } catch (x) { error.value = mensajeError(x) }
}

function editarTarifa(c) { tarifa.value = { ...c }; error.value = ''; ok.value = '' }
async function guardarTarifa() {
  const t = tarifa.value
  try {
    await http.put(`/catalogo/categorias/${t.codigo}/tarifas`, {
      tarifaSoloHoja: Number(t.tarifaSoloHoja) || 0, tarifaBarnizUrbano: Number(t.tarifaBarnizUrbano) || 0, tarifaBarnizRural: Number(t.tarifaBarnizRural) || 0,
      tarifaInstalUrbano: Number(t.tarifaInstalUrbano) || 0, tarifaInstalRural: Number(t.tarifaInstalRural) || 0 })
    tarifa.value = null; ok.value = 'Tarifas guardadas'; await cargar()
  } catch (e) { error.value = mensajeError(e) }
}
</script>

<template>
  <div class="d-flex justify-content-between align-items-center mb-3">
    <h4 class="m-0">Catálogo y precios</h4>
    <button v-if="puedeEditar && tab === 'items'" class="btn btn-primary" @click="nuevo"><i class="bi bi-plus-lg"></i> Nuevo ítem</button>
  </div>
  <div v-if="error" class="alert alert-danger">{{ error }}</div>
  <div v-if="ok" class="alert alert-success py-2">{{ ok }}</div>
  <div class="alert alert-light border py-2 small">Los cambios de precio afectan solo a las <b>cotizaciones nuevas</b>; las ya emitidas conservan el precio con que se cotizaron.</div>

  <ul class="nav nav-tabs mb-3">
    <li class="nav-item"><a class="nav-link" :class="{ active: tab === 'items' }" href="#" @click.prevent="tab = 'items'">Productos</a></li>
    <li class="nav-item"><a class="nav-link" :class="{ active: tab === 'tarifas' }" href="#" @click.prevent="tab = 'tarifas'">Tarifas por categoría</a></li>
  </ul>

  <template v-if="tab === 'items'">
    <div class="row g-2 mb-3 align-items-center">
      <div class="col-md-5"><input v-model="q" class="form-control" placeholder="Buscar por código, nombre o categoría…" /></div>
      <div v-if="puedeEditar" class="col-auto form-check ms-2"><input id="inact" v-model="verInactivos" type="checkbox" class="form-check-input" /><label for="inact" class="form-check-label">Mostrar inactivos</label></div>
    </div>
    <div class="card"><div class="table-responsive"><table class="table table-sm table-hover align-middle m-0">
      <thead class="table-light"><tr><th>Código</th><th>Categoría</th><th>Ítem</th><th>Unidad</th><th class="num">Precio sin fact.</th><th class="num">Precio con fact.</th>
        <th v-if="puedeEditar" class="num">Costo est.</th><th v-if="puedeEditar">Estado</th><th v-if="puedeEditar"></th></tr></thead>
      <tbody><tr v-for="i in filtrados" :key="i.codigoItem" :class="{ 'text-muted': i.estado === 'INACTIVO' }">
        <td class="fw-semibold">{{ i.codigoItem }}</td><td>{{ i.categoriaCodigo }}</td><td>{{ i.especificacion }}</td><td>{{ i.unidadCobro }}</td>
        <td class="num">{{ bs(i.precioBase) }}</td><td class="num">{{ bs(i.precioConFactura) }}</td>
        <td v-if="puedeEditar" class="num">{{ bs(i.costoProduccionEst) }}</td>
        <td v-if="puedeEditar"><span class="badge" :class="i.estado === 'INACTIVO' ? 'text-bg-secondary' : 'text-bg-success'">{{ i.estado }}</span></td>
        <td v-if="puedeEditar" class="text-nowrap">
          <button class="btn btn-sm btn-outline-primary me-1" title="Editar" @click="editar(i)"><i class="bi bi-pencil"></i></button>
          <button v-if="i.estado !== 'INACTIVO'" class="btn btn-sm btn-outline-danger" title="Desactivar" @click="estado(i, 'INACTIVO')"><i class="bi bi-eye-slash"></i></button>
          <button v-else class="btn btn-sm btn-outline-success" title="Activar" @click="estado(i, 'ACTIVO')"><i class="bi bi-eye"></i></button></td>
      </tr><tr v-if="!filtrados.length"><td colspan="9" class="text-center text-muted py-3">Sin resultados</td></tr></tbody>
    </table></div></div>
  </template>

  <template v-else>
    <div class="card"><div class="table-responsive"><table class="table table-sm align-middle m-0">
      <thead class="table-light"><tr><th>Categoría</th><th>Unidad</th><th class="num">Solo hoja (desc.)</th><th class="num">Barniz urbano</th><th class="num">Barniz rural</th><th class="num">Instal. urbano</th><th class="num">Instal. rural</th><th v-if="puedeEditar"></th></tr></thead>
      <tbody><tr v-for="c in categorias" :key="c.codigo"><td class="fw-semibold">{{ c.codigo }}<div class="small text-muted">{{ c.nombre }}</div></td><td>{{ c.unidadCobro }}</td>
        <td class="num">{{ bs(c.tarifaSoloHoja) }}</td><td class="num">{{ bs(c.tarifaBarnizUrbano) }}</td><td class="num">{{ bs(c.tarifaBarnizRural) }}</td>
        <td class="num">{{ bs(c.tarifaInstalUrbano) }}</td><td class="num">{{ bs(c.tarifaInstalRural) }}</td>
        <td v-if="puedeEditar"><button class="btn btn-sm btn-outline-primary" @click="editarTarifa(c)"><i class="bi bi-pencil"></i></button></td></tr></tbody>
    </table></div></div>
    <p class="small text-muted mt-2">Montos fijos <b>por unidad</b>. Con valor 0 la opción no aplica a esa categoría (en el cotizador la casilla queda deshabilitada).</p>
  </template>

  <!-- modal ítem -->
  <div v-if="form" class="modal d-block" style="background:rgba(0,0,0,.4)"><div class="modal-dialog modal-lg"><div class="modal-content">
    <div class="modal-header"><h6 class="modal-title">{{ esNuevo ? 'Nuevo ítem' : 'Editar ' + form.codigoItem }}</h6></div>
    <div class="modal-body row g-2">
      <div v-if="error" class="col-12"><div class="alert alert-danger py-2 m-0">{{ error }}</div></div>
      <div class="col-md-4"><label class="form-label">Código *</label><input v-model="form.codigoItem" class="form-control text-uppercase" :disabled="!esNuevo" maxlength="20" placeholder="Ej. PLA-X" /></div>
      <div class="col-md-8"><label class="form-label">Categoría *</label>
        <select v-model="form.categoriaCodigo" class="form-select" :disabled="!esNuevo"><option v-for="c in categorias" :key="c.codigo" :value="c.codigo">{{ c.codigo }} — {{ c.nombre }} ({{ c.unidadCobro }})</option></select>
        <div v-if="!esNuevo" class="form-text">El código y la categoría no se cambian: los pedidos existentes los usan.</div></div>
      <div class="col-12"><label class="form-label">Nombre / especificación *</label><input v-model="form.especificacion" class="form-control" maxlength="180" /></div>
      <div class="col-12"><label class="form-label">Descripción</label><input v-model="form.descripcion" class="form-control" /></div>
      <div class="col-md-4"><label class="form-label">Precio sin factura * <small class="text-muted">(Bs por m² / ml)</small></label><input v-model="form.precioBase" type="number" min="0" step="0.01" class="form-control" /></div>
      <div class="col-md-4"><label class="form-label">Precio con factura</label>
        <input v-if="autoFactura" :value="facturaCalculada" class="form-control" disabled />
        <input v-else v-model="form.precioConFactura" type="number" min="0" step="0.01" class="form-control" />
        <div class="form-check mt-1"><input id="auto" v-model="autoFactura" type="checkbox" class="form-check-input" /><label for="auto" class="form-check-label small">Calcular (× 1,13)</label></div></div>
      <div class="col-md-2"><label class="form-label">Costo est.</label><input v-model="form.costoProduccionEst" type="number" min="0" step="0.01" class="form-control" /></div>
      <div class="col-md-2"><label class="form-label">Días prod.</label><input v-model="form.tiempoEstProdDias" type="number" min="1" class="form-control" /></div>
    </div>
    <div class="modal-footer"><button class="btn btn-light" @click="form = null">Cancelar</button>
      <button class="btn btn-primary" :disabled="!form.codigoItem || !form.especificacion || form.precioBase === ''" @click="guardar">Guardar</button></div>
  </div></div></div>

  <!-- modal tarifas -->
  <div v-if="tarifa" class="modal d-block" style="background:rgba(0,0,0,.4)"><div class="modal-dialog"><div class="modal-content">
    <div class="modal-header"><h6 class="modal-title">Tarifas de {{ tarifa.codigo }} — {{ tarifa.nombre }}</h6></div>
    <div class="modal-body row g-2">
      <div v-if="error" class="col-12"><div class="alert alert-danger py-2 m-0">{{ error }}</div></div>
      <div class="col-12"><label class="form-label">Solo hoja (descuento por unidad)</label><input v-model="tarifa.tarifaSoloHoja" type="number" min="0" step="0.01" class="form-control" /></div>
      <div class="col-6"><label class="form-label">Barnizado urbano</label><input v-model="tarifa.tarifaBarnizUrbano" type="number" min="0" step="0.01" class="form-control" /></div>
      <div class="col-6"><label class="form-label">Barnizado rural</label><input v-model="tarifa.tarifaBarnizRural" type="number" min="0" step="0.01" class="form-control" /></div>
      <div class="col-6"><label class="form-label">Instalación urbano</label><input v-model="tarifa.tarifaInstalUrbano" type="number" min="0" step="0.01" class="form-control" /></div>
      <div class="col-6"><label class="form-label">Instalación rural</label><input v-model="tarifa.tarifaInstalRural" type="number" min="0" step="0.01" class="form-control" /></div>
    </div>
    <div class="modal-footer"><button class="btn btn-light" @click="tarifa = null">Cancelar</button><button class="btn btn-primary" @click="guardarTarifa">Guardar</button></div>
  </div></div></div>
</template>
