<script setup>
import { ref, onMounted } from 'vue'
import http, { mensajeError } from '../api/http'
import { fechaHora, estadoTxt } from '../utils/format'
import { exportarCsv } from '../utils/csv'

const f = ref({ pedidoId: '', usuario: '', desde: '', hasta: '' })
const tab = ref('registro'), resumen = ref(null), exportando = ref(false)
const pag = ref({ contenido: [], pagina: 0, totalPaginas: 0, totalElementos: 0 }), error = ref('')
async function cargar(p = 0) {
  error.value = ''
  try {
    pag.value = (await http.get('/auditoria/bitacora', { params: { page: p, size: 25, pedidoId: f.value.pedidoId || undefined,
      usuario: f.value.usuario || undefined, desde: f.value.desde || undefined, hasta: f.value.hasta || undefined } })).data
  } catch (e) { error.value = mensajeError(e) }
}
async function cargarResumen() {
  try { resumen.value = (await http.get('/auditoria/resumen', { params: { desde: f.value.desde || undefined, hasta: f.value.hasta || undefined } })).data }
  catch (e) { error.value = mensajeError(e) }
}
function buscar() { cargar(0); cargarResumen() }
const horas = (h) => (h === null || h === undefined ? '—' : h < 1 ? `${Math.round(h * 60)} min` : h < 48 ? `${h.toFixed(1)} h` : `${(h / 24).toFixed(1)} d`)

// exporta TODO lo que cumple los filtros (por páginas de 100)
async function exportar() {
  exportando.value = true; error.value = ''
  try {
    const filas = []
    for (let p = 0; p < 100; p++) {
      const { data } = await http.get('/auditoria/bitacora', { params: { page: p, size: 100, pedidoId: f.value.pedidoId || undefined,
        usuario: f.value.usuario || undefined, desde: f.value.desde || undefined, hasta: f.value.hasta || undefined } })
      filas.push(...data.contenido)
      if (p + 1 >= data.totalPaginas) break
    }
    exportarCsv('bitacora.csv', [
      { titulo: 'Código', valor: 'codigoBitacora' }, { titulo: 'Fecha', valor: (b) => fechaHora(b.fechaHora) }, { titulo: 'Pedido', valor: 'pedidoId' },
      { titulo: 'Estado anterior', valor: 'estadoAnterior' }, { titulo: 'Estado nuevo', valor: 'estadoNuevo' }, { titulo: 'Usuario', valor: 'usuario' },
      { titulo: 'Rol', valor: 'rol' }, { titulo: 'Observaciones', valor: 'observaciones' }], filas)
  } catch (e) { error.value = mensajeError(e) } finally { exportando.value = false }
}
onMounted(() => { cargar(); cargarResumen() })
</script>

<template>
  <h4 class="mb-3">Auditoría</h4>
  <div v-if="error" class="alert alert-danger">{{ error }}</div>
  <form class="row g-2 mb-3 align-items-end" @submit.prevent="buscar">
    <div class="col-auto"><label class="form-label small m-0">Pedido</label><input v-model="f.pedidoId" class="form-control" placeholder="PED-2026-…" /></div>
    <div class="col-auto"><label class="form-label small m-0">Usuario</label><input v-model="f.usuario" class="form-control" /></div>
    <div class="col-auto"><label class="form-label small m-0">Desde</label><input v-model="f.desde" type="date" class="form-control" /></div>
    <div class="col-auto"><label class="form-label small m-0">Hasta</label><input v-model="f.hasta" type="date" class="form-control" /></div>
    <div class="col-auto"><button class="btn btn-primary"><i class="bi bi-search"></i> Buscar</button>
      <button type="button" class="btn btn-outline-secondary ms-1" :disabled="exportando" @click="exportar"><i class="bi bi-download"></i> {{ exportando ? 'Exportando…' : 'CSV (Excel)' }}</button></div>
  </form>
  <ul class="nav nav-tabs mb-3">
    <li class="nav-item"><a class="nav-link" :class="{ active: tab === 'registro' }" href="#" @click.prevent="tab = 'registro'">Registro</a></li>
    <li class="nav-item"><a class="nav-link" :class="{ active: tab === 'reporte' }" href="#" @click.prevent="tab = 'reporte'">Reporte de actividad</a></li>
  </ul>

  <template v-if="tab === 'reporte' && resumen">
    <div class="row g-3 mb-3">
      <div class="col-6 col-lg-3"><div class="card"><div class="card-body py-2"><div class="small text-muted">Cambios registrados</div><b class="fs-4">{{ resumen.totalCambios }}</b></div></div></div>
      <div class="col-6 col-lg-3"><div class="card"><div class="card-body py-2"><div class="small text-muted">Pedidos involucrados</div><b class="fs-4">{{ resumen.pedidosInvolucrados }}</b></div></div></div>
      <div class="col-6 col-lg-3"><div class="card"><div class="card-body py-2"><div class="small text-muted">Reprocesos (calidad → producción)</div><b class="fs-4" :class="resumen.reprocesos ? 'text-danger' : ''">{{ resumen.reprocesos }}</b></div></div></div>
      <div class="col-6 col-lg-3"><div class="card"><div class="card-body py-2"><div class="small text-muted">Anulaciones</div><b class="fs-4">{{ resumen.anulaciones }}</b></div></div></div>
    </div>
    <div class="row g-3">
      <div class="col-md-6"><div class="card h-100"><div class="card-header">Actividad por usuario</div>
        <table class="table table-sm m-0"><thead><tr><th>Usuario</th><th>Rol</th><th class="num">Acciones</th></tr></thead>
          <tbody><tr v-for="u in resumen.porUsuario" :key="u.usuario + u.rol"><td>{{ u.usuario }}</td><td>{{ u.rol }}</td><td class="num">{{ u.acciones }}</td></tr>
            <tr v-if="!resumen.porUsuario.length"><td colspan="3" class="text-muted">Sin datos</td></tr></tbody></table></div></div>
      <div class="col-md-6"><div class="card h-100"><div class="card-header">Tiempo promedio en cada estado</div>
        <table class="table table-sm m-0"><thead><tr><th>Estado</th><th class="num">Veces</th><th class="num">Promedio</th></tr></thead>
          <tbody><tr v-for="e in resumen.porEstado" :key="e.estado"><td>{{ estadoTxt(e.estado) }}</td><td class="num">{{ e.cambios }}</td><td class="num">{{ horas(e.horasPromedio) }}</td></tr>
            <tr v-if="!resumen.porEstado.length"><td colspan="3" class="text-muted">Sin datos</td></tr></tbody></table>
        <div class="card-footer small text-muted">El promedio solo cuenta estados que el pedido ya abandonó. Respeta las fechas del filtro.</div></div></div>
    </div>
  </template>

  <template v-if="tab === 'registro'">
  <div class="card"><div class="table-responsive"><table class="table table-sm align-middle m-0">
    <thead class="table-light"><tr><th>Fecha</th><th>Pedido</th><th>Cambio</th><th>Usuario</th><th>Rol</th><th>Observaciones</th></tr></thead>
    <tbody><tr v-for="b in pag.contenido" :key="b.codigoBitacora">
      <td>{{ fechaHora(b.fechaHora) }}</td><td><router-link :to="'/pedidos/' + b.pedidoId">{{ b.pedidoId }}</router-link></td>
      <td>{{ b.estadoAnterior || '—' }} → <b>{{ b.estadoNuevo }}</b></td><td>{{ b.usuario }}</td><td>{{ b.rol }}</td><td class="small">{{ b.observaciones }}</td></tr>
      <tr v-if="!pag.contenido.length"><td colspan="6" class="text-center text-muted py-3">Sin registros</td></tr></tbody>
  </table></div></div>
  <div class="d-flex justify-content-between align-items-center mt-2">
    <small class="text-muted">{{ pag.totalElementos }} registros</small>
    <div class="btn-group">
      <button class="btn btn-outline-secondary btn-sm" :disabled="pag.pagina <= 0" @click="cargar(pag.pagina - 1)">‹</button>
      <button class="btn btn-outline-secondary btn-sm" disabled>{{ pag.pagina + 1 }} / {{ Math.max(pag.totalPaginas, 1) }}</button>
      <button class="btn btn-outline-secondary btn-sm" :disabled="pag.pagina + 1 >= pag.totalPaginas" @click="cargar(pag.pagina + 1)">›</button>
    </div>
  </div>
  </template>
</template>
