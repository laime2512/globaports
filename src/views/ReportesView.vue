<script setup>
import { ref, computed, onMounted } from 'vue'
import http, { mensajeError } from '../api/http'
import { bs, fecha, estadoTxt, ESTADOS } from '../utils/format'
import { exportarCsv, hoyISO, inicioMesISO } from '../utils/csv'

const desde = ref(inicioMesISO()), hasta = ref(hoyISO()), estado = ref('')
const filas = ref([]), error = ref(''), cargando = ref(false)
const vista = ref('resumen')            // resumen | cobrar | entregas | cotiz
const todos = ref(null)                 // todos los documentos (sin filtro de fechas), se carga al abrir las otras pestañas

async function abrir(v) {
  vista.value = v
  if (v === 'resumen' || todos.value) return
  error.value = ''; cargando.value = true
  try { todos.value = (await http.get('/reportes/pedidos')).data }
  catch (e) { error.value = mensajeError(e) } finally { cargando.value = false }
}
const aFecha = (s) => new Date(String(s).slice(0, 10) + 'T00:00:00')
const hoy0 = () => { const d = new Date(); d.setHours(0, 0, 0, 0); return d }
const dias = (a, b) => Math.round((b - a) / 86400000)

// Cuentas por cobrar con antigüedad de la deuda
const porCobrar = computed(() => (todos.value || [])
  .filter((f) => f.tipoDocumento === 'PEDIDO' && f.estadoActual !== 'ANULADO' && Number(f.saldoPendiente) > 0)
  .map((f) => ({ ...f, antig: dias(aFecha(f.fechaIngreso), hoy0()) }))
  .sort((a, b) => Number(b.saldoPendiente) - Number(a.saldoPendiente)))
const tramos = computed(() => {
  const t = [['0 – 30 días', 0, 30], ['31 – 60 días', 31, 60], ['Más de 60 días', 61, 1e9]]
  return t.map(([n, a, b]) => {
    const l = porCobrar.value.filter((f) => f.antig >= a && f.antig <= b)
    return { n, cant: l.length, monto: sum(l, 'saldoPendiente') }
  })
})

// Agenda de entregas
const agenda = computed(() => (todos.value || [])
  .filter((f) => f.tipoDocumento === 'PEDIDO' && !['ENTREGADO', 'ANULADO', 'COTIZACION'].includes(f.estadoActual))
  .map((f) => ({ ...f, faltan: dias(hoy0(), aFecha(f.fechaEntregaComprometida)) }))
  .sort((a, b) => a.faltan - b.faltan))
const gruposAgenda = computed(() => ({
  atrasados: agenda.value.filter((f) => f.faltan < 0).length,
  hoy: agenda.value.filter((f) => f.faltan === 0).length,
  semana: agenda.value.filter((f) => f.faltan > 0 && f.faltan <= 7).length,
  despues: agenda.value.filter((f) => f.faltan > 7).length
}))
const claseEntrega = (d) => (d < 0 ? 'text-danger fw-bold' : d === 0 ? 'text-warning fw-bold' : d <= 7 ? 'text-primary' : 'text-muted')
const textoEntrega = (d) => (d < 0 ? `Atrasado ${-d} d` : d === 0 ? 'Hoy' : `En ${d} d`)

// Cotizaciones abiertas para seguimiento comercial
const cotizAbiertas = computed(() => (todos.value || [])
  .filter((f) => f.estadoActual === 'COTIZACION')
  .map((f) => ({ ...f, antig: dias(aFecha(f.fechaIngreso), hoy0()) }))
  .sort((a, b) => b.antig - a.antig))

function csvLista(nombre, cols, datos) { exportarCsv(`${nombre}_${hoyISO()}.csv`, cols, datos) }

async function cargar() {
  error.value = ''; cargando.value = true
  try { filas.value = (await http.get('/reportes/pedidos', { params: { desde: desde.value || undefined, hasta: hasta.value || undefined, estado: estado.value || undefined } })).data }
  catch (e) { error.value = mensajeError(e) } finally { cargando.value = false }
}
onMounted(cargar)

const validos = computed(() => filas.value.filter((f) => f.estadoActual !== 'ANULADO' && f.tipoDocumento === 'PEDIDO'))
const sum = (arr, k) => arr.reduce((s, f) => s + Number(f[k] || 0), 0)
const resumen = computed(() => ({
  pedidos: validos.value.length, ventas: sum(validos.value, 'totalPedido'), cobrado: sum(validos.value, 'totalPagado'),
  saldo: sum(validos.value, 'saldoPendiente'), costo: sum(validos.value, 'costoEstimado'), margen: sum(validos.value, 'margenBruto'),
  unidades: sum(validos.value, 'totalUnidades')
}))
const cumplimiento = computed(() => {
  const m = {}
  for (const f of validos.value) m[f.indicadorCumplimiento] = (m[f.indicadorCumplimiento] || 0) + 1
  return Object.entries(m)
})
const porVendedor = computed(() => {
  const m = {}
  for (const f of validos.value) {
    const v = (m[f.vendedor] ||= { vendedor: f.vendedor, pedidos: 0, ventas: 0 })
    v.pedidos++; v.ventas += Number(f.totalPedido)
  }
  return Object.values(m).sort((a, b) => b.ventas - a.ventas)
})
function csv() {
  exportarCsv(`reporte_pedidos_${desde.value}_${hasta.value}.csv`, [
    { titulo: 'Pedido', valor: 'idPedido' }, { titulo: 'Tipo', valor: 'tipoDocumento' }, { titulo: 'Fecha ingreso', valor: (f) => fecha(f.fechaIngreso) },
    { titulo: 'Entrega comprometida', valor: (f) => fecha(f.fechaEntregaComprometida) }, { titulo: 'Cumplimiento', valor: 'indicadorCumplimiento' },
    { titulo: 'Estado', valor: 'estadoActual' }, { titulo: 'Cliente', valor: 'cliente' }, { titulo: 'Vendedor', valor: 'vendedor' },
    { titulo: 'Unidades', valor: 'totalUnidades' }, { titulo: 'Medida (m2/ml)', valor: 'totalMedida' }, { titulo: 'Total', valor: 'totalPedido' },
    { titulo: 'Costo estimado', valor: 'costoEstimado' }, { titulo: 'Margen', valor: 'margenBruto' }, { titulo: 'Pagado', valor: 'totalPagado' },
    { titulo: 'Saldo', valor: 'saldoPendiente' }, { titulo: 'Estado pago', valor: 'estadoPago' }], filas.value)
}
</script>

<template>
  <h4 class="mb-3">Reportes gerenciales</h4>
  <div v-if="error" class="alert alert-danger">{{ error }}</div>
  <ul class="nav nav-tabs mb-3">
    <li v-for="[k, t] in [['resumen', 'Resumen de ventas'], ['cobrar', 'Cuentas por cobrar'], ['entregas', 'Agenda de entregas'], ['cotiz', 'Cotizaciones abiertas']]" :key="k" class="nav-item">
      <a href="#" class="nav-link" :class="{ active: vista === k }" @click.prevent="abrir(k)">{{ t }}</a></li>
  </ul>
  <div v-if="cargando && vista !== 'resumen'" class="text-muted">Cargando…</div>

  <template v-if="vista === 'resumen'">
  <div class="row g-2 mb-3 align-items-end">
    <div class="col-auto"><label class="form-label small m-0">Desde</label><input v-model="desde" type="date" class="form-control" /></div>
    <div class="col-auto"><label class="form-label small m-0">Hasta</label><input v-model="hasta" type="date" class="form-control" /></div>
    <div class="col-auto"><label class="form-label small m-0">Estado</label><select v-model="estado" class="form-select"><option value="">Todos</option>
      <option v-for="(v, k) in ESTADOS" :key="k" :value="k">{{ v[0] }}</option></select></div>
    <div class="col-auto"><button class="btn btn-primary" :disabled="cargando" @click="cargar"><i class="bi bi-search"></i> Consultar</button>
      <button class="btn btn-outline-secondary ms-1" @click="csv"><i class="bi bi-download"></i> CSV (Excel)</button></div>
  </div>

  <div class="row g-3 mb-3">
    <div class="col-6 col-lg-2"><div class="card"><div class="card-body py-2"><div class="small text-muted">Pedidos</div><b class="fs-5">{{ resumen.pedidos }}</b></div></div></div>
    <div class="col-6 col-lg-2"><div class="card"><div class="card-body py-2"><div class="small text-muted">Ventas Bs.</div><b class="fs-5">{{ bs(resumen.ventas) }}</b></div></div></div>
    <div class="col-6 col-lg-2"><div class="card"><div class="card-body py-2"><div class="small text-muted">Cobrado Bs.</div><b class="fs-5 text-success">{{ bs(resumen.cobrado) }}</b></div></div></div>
    <div class="col-6 col-lg-2"><div class="card"><div class="card-body py-2"><div class="small text-muted">Saldo Bs.</div><b class="fs-5 text-danger">{{ bs(resumen.saldo) }}</b></div></div></div>
    <div class="col-6 col-lg-2"><div class="card"><div class="card-body py-2"><div class="small text-muted">Margen est. Bs.</div><b class="fs-5">{{ bs(resumen.margen) }}</b></div></div></div>
    <div class="col-6 col-lg-2"><div class="card"><div class="card-body py-2"><div class="small text-muted">Unidades</div><b class="fs-5">{{ resumen.unidades }}</b></div></div></div>
  </div>
  <div class="row g-3 mb-3">
    <div class="col-md-6"><div class="card h-100"><div class="card-header">Ventas por vendedor</div>
      <table class="table table-sm m-0"><tbody><tr v-for="v in porVendedor" :key="v.vendedor"><td>{{ v.vendedor }}</td><td>{{ v.pedidos }} ped.</td><td class="num">Bs. {{ bs(v.ventas) }}</td></tr>
        <tr v-if="!porVendedor.length"><td class="text-muted">Sin datos</td></tr></tbody></table></div></div>
    <div class="col-md-6"><div class="card h-100"><div class="card-header">Cumplimiento de entrega</div>
      <table class="table table-sm m-0"><tbody><tr v-for="[k, n] in cumplimiento" :key="k"><td>{{ k }}</td><td class="num">{{ n }}</td></tr>
        <tr v-if="!cumplimiento.length"><td class="text-muted">Sin datos</td></tr></tbody></table></div></div>
  </div>

  <div class="card"><div class="table-responsive"><table class="table table-sm table-hover align-middle m-0">
    <thead class="table-light"><tr><th>Pedido</th><th>Ingreso</th><th>Cliente</th><th>Vendedor</th><th>Estado</th><th>Cumplimiento</th><th class="num">Total</th><th class="num">Pagado</th><th class="num">Saldo</th></tr></thead>
    <tbody><tr v-for="f in filas" :key="f.idPedido" style="cursor:pointer" @click="$router.push('/pedidos/' + f.idPedido)">
      <td class="fw-semibold">{{ f.idPedido }}</td><td>{{ fecha(f.fechaIngreso) }}</td><td>{{ f.cliente }}</td><td>{{ f.vendedor }}</td><td>{{ estadoTxt(f.estadoActual) }}</td>
      <td><small>{{ f.indicadorCumplimiento }}</small></td><td class="num">{{ bs(f.totalPedido) }}</td><td class="num">{{ bs(f.totalPagado) }}</td><td class="num">{{ bs(f.saldoPendiente) }}</td></tr>
      <tr v-if="!filas.length"><td colspan="9" class="text-center text-muted py-3">Sin datos</td></tr></tbody>
  </table></div></div>
  <p class="small text-muted mt-2">Los totales excluyen cotizaciones y pedidos anulados. El margen usa el costo estimado de cada ítem (hoy 0 para el catálogo nuevo: cárguelo para que el margen sea real).</p>
  </template>

  <!-- CUENTAS POR COBRAR -->
  <template v-if="vista === 'cobrar' && todos">
    <div class="row g-3 mb-3">
      <div class="col-6 col-lg-3"><div class="card"><div class="card-body py-2"><div class="small text-muted">Total por cobrar Bs.</div><b class="fs-5 text-danger">{{ bs(sum(porCobrar, 'saldoPendiente')) }}</b></div></div></div>
      <div v-for="t in tramos" :key="t.n" class="col-6 col-lg-3"><div class="card"><div class="card-body py-2"><div class="small text-muted">{{ t.n }} · {{ t.cant }} ped.</div><b class="fs-5">{{ bs(t.monto) }}</b></div></div></div>
    </div>
    <div class="mb-2"><button class="btn btn-outline-secondary btn-sm" @click="csvLista('cuentas_por_cobrar', [{ titulo: 'Pedido', valor: 'idPedido' }, { titulo: 'Cliente', valor: 'cliente' }, { titulo: 'Vendedor', valor: 'vendedor' }, { titulo: 'Ingreso', valor: (f) => fecha(f.fechaIngreso) }, { titulo: 'Antigüedad (días)', valor: 'antig' }, { titulo: 'Total', valor: 'totalPedido' }, { titulo: 'Pagado', valor: 'totalPagado' }, { titulo: 'Saldo', valor: 'saldoPendiente' }], porCobrar)"><i class="bi bi-download"></i> CSV (Excel)</button></div>
    <div class="card"><div class="table-responsive"><table class="table table-sm table-hover align-middle m-0">
      <thead class="table-light"><tr><th>Pedido</th><th>Cliente</th><th>Vendedor</th><th>Estado</th><th class="num">Antigüedad</th><th class="num">Total</th><th class="num">Pagado</th><th class="num">Saldo</th></tr></thead>
      <tbody><tr v-for="f in porCobrar" :key="f.idPedido" style="cursor:pointer" @click="$router.push('/pedidos/' + f.idPedido)">
        <td class="fw-semibold">{{ f.idPedido }}</td><td>{{ f.cliente }}</td><td>{{ f.vendedor }}</td><td>{{ estadoTxt(f.estadoActual) }}</td>
        <td class="num" :class="{ 'text-danger': f.antig > 60 }">{{ f.antig }} d</td><td class="num">{{ bs(f.totalPedido) }}</td><td class="num">{{ bs(f.totalPagado) }}</td><td class="num fw-semibold">{{ bs(f.saldoPendiente) }}</td></tr>
        <tr v-if="!porCobrar.length"><td colspan="8" class="text-center text-muted py-3">No hay saldos pendientes</td></tr></tbody>
    </table></div></div>
    <p class="small text-muted mt-2">Pedidos no anulados con saldo mayor a cero. La antigüedad se cuenta desde la fecha de ingreso del pedido.</p>
  </template>

  <!-- AGENDA DE ENTREGAS -->
  <template v-if="vista === 'entregas' && todos">
    <div class="row g-3 mb-3">
      <div class="col-6 col-lg-3"><div class="card border-danger"><div class="card-body py-2"><div class="small text-muted">Atrasados</div><b class="fs-5 text-danger">{{ gruposAgenda.atrasados }}</b></div></div></div>
      <div class="col-6 col-lg-3"><div class="card border-warning"><div class="card-body py-2"><div class="small text-muted">Para hoy</div><b class="fs-5">{{ gruposAgenda.hoy }}</b></div></div></div>
      <div class="col-6 col-lg-3"><div class="card"><div class="card-body py-2"><div class="small text-muted">Próximos 7 días</div><b class="fs-5">{{ gruposAgenda.semana }}</b></div></div></div>
      <div class="col-6 col-lg-3"><div class="card"><div class="card-body py-2"><div class="small text-muted">Después</div><b class="fs-5">{{ gruposAgenda.despues }}</b></div></div></div>
    </div>
    <div class="mb-2"><button class="btn btn-outline-secondary btn-sm" @click="csvLista('agenda_entregas', [{ titulo: 'Pedido', valor: 'idPedido' }, { titulo: 'Cliente', valor: 'cliente' }, { titulo: 'Estado', valor: 'estadoActual' }, { titulo: 'Entrega', valor: (f) => fecha(f.fechaEntregaComprometida) }, { titulo: 'Días', valor: 'faltan' }, { titulo: 'Unidades', valor: 'totalUnidades' }, { titulo: 'Saldo', valor: 'saldoPendiente' }], agenda)"><i class="bi bi-download"></i> CSV (Excel)</button></div>
    <div class="card"><div class="table-responsive"><table class="table table-sm table-hover align-middle m-0">
      <thead class="table-light"><tr><th>Entrega</th><th>Plazo</th><th>Pedido</th><th>Cliente</th><th>Estado</th><th>Prioridad</th><th class="num">Uds.</th><th class="num">Saldo</th></tr></thead>
      <tbody><tr v-for="f in agenda" :key="f.idPedido" style="cursor:pointer" @click="$router.push('/pedidos/' + f.idPedido)">
        <td>{{ fecha(f.fechaEntregaComprometida) }}</td><td :class="claseEntrega(f.faltan)">{{ textoEntrega(f.faltan) }}</td>
        <td class="fw-semibold">{{ f.idPedido }}</td><td>{{ f.cliente }}</td><td>{{ estadoTxt(f.estadoActual) }}</td><td>{{ f.prioridad }}</td>
        <td class="num">{{ f.totalUnidades }}</td><td class="num">{{ bs(f.saldoPendiente) }}</td></tr>
        <tr v-if="!agenda.length"><td colspan="8" class="text-center text-muted py-3">No hay entregas pendientes</td></tr></tbody>
    </table></div></div>
    <p class="small text-muted mt-2">Pedidos aún no entregados, ordenados por fecha comprometida. Úselo como lista de trabajo diaria de despacho; el saldo indica lo que se debe cobrar al entregar.</p>
  </template>

  <!-- COTIZACIONES ABIERTAS -->
  <template v-if="vista === 'cotiz' && todos">
    <div class="row g-3 mb-3">
      <div class="col-6 col-lg-3"><div class="card"><div class="card-body py-2"><div class="small text-muted">Cotizaciones abiertas</div><b class="fs-5">{{ cotizAbiertas.length }}</b></div></div></div>
      <div class="col-6 col-lg-3"><div class="card"><div class="card-body py-2"><div class="small text-muted">Monto potencial Bs.</div><b class="fs-5">{{ bs(sum(cotizAbiertas, 'totalPedido')) }}</b></div></div></div>
      <div class="col-6 col-lg-3"><div class="card"><div class="card-body py-2"><div class="small text-muted">Con más de 15 días</div><b class="fs-5 text-warning">{{ cotizAbiertas.filter((f) => f.antig > 15).length }}</b></div></div></div>
    </div>
    <div class="card"><div class="table-responsive"><table class="table table-sm table-hover align-middle m-0">
      <thead class="table-light"><tr><th>Cotización</th><th>Fecha</th><th class="num">Antigüedad</th><th>Cliente</th><th>Vendedor</th><th class="num">Total</th></tr></thead>
      <tbody><tr v-for="f in cotizAbiertas" :key="f.idPedido" style="cursor:pointer" @click="$router.push('/pedidos/' + f.idPedido)">
        <td class="fw-semibold">{{ f.idPedido }}</td><td>{{ fecha(f.fechaIngreso) }}</td><td class="num" :class="{ 'text-warning': f.antig > 15 }">{{ f.antig }} d</td>
        <td>{{ f.cliente }}</td><td>{{ f.vendedor }}</td><td class="num">{{ bs(f.totalPedido) }}</td></tr>
        <tr v-if="!cotizAbiertas.length"><td colspan="6" class="text-center text-muted py-3">No hay cotizaciones abiertas</td></tr></tbody>
    </table></div></div>
    <p class="small text-muted mt-2">Cotizaciones que todavía no se convirtieron en pedido: la lista de seguimiento para llamar a los clientes, empezando por las más antiguas.</p>
  </template>
</template>
