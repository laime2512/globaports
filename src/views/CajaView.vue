<script setup>
import { ref, onMounted } from 'vue'
import http, { mensajeError } from '../api/http'
import { bs, fechaHora, fecha } from '../utils/format'
import { exportarCsv, hoyISO, inicioMesISO } from '../utils/csv'

const tab = ref('recaudacion')
const desde = ref(inicioMesISO()), hasta = ref(hoyISO()), metodo = ref(''), estado = ref('')
const caja = ref({ totalesPorMetodo: [], totalNeto: 0, pagos: [] }), porCobrar = ref([]), error = ref('')

async function cargar() {
  error.value = ''
  try {
    caja.value = (await http.get('/caja/pagos', { params: { desde: desde.value || undefined, hasta: hasta.value || undefined, metodo: metodo.value || undefined, estado: estado.value || undefined } })).data
    porCobrar.value = (await http.get('/caja/por-cobrar')).data
  } catch (e) { error.value = mensajeError(e) }
}
onMounted(cargar)
const totalSaldo = () => porCobrar.value.reduce((s, p) => s + Number(p.saldo), 0)
function csv() {
  exportarCsv(`recaudacion_${desde.value}_${hasta.value}.csv`, [
    { titulo: 'Recibo', valor: 'codigoRecibo' }, { titulo: 'Fecha', valor: (p) => fechaHora(p.fechaHora) }, { titulo: 'Pedido', valor: 'pedidoId' },
    { titulo: 'Cliente', valor: 'cliente' }, { titulo: 'Tipo', valor: 'tipoPago' }, { titulo: 'Método', valor: 'metodoPago' },
    { titulo: 'Monto', valor: 'monto' }, { titulo: 'Referencia', valor: 'referencia' }, { titulo: 'Cobrado por', valor: 'cobradoPor' }, { titulo: 'Estado', valor: 'estadoRecibo' }], caja.value.pagos)
}
</script>

<template>
  <h4 class="mb-3">Pagos y caja</h4>
  <div v-if="error" class="alert alert-danger">{{ error }}</div>
  <ul class="nav nav-tabs mb-3">
    <li class="nav-item"><a class="nav-link" :class="{ active: tab === 'recaudacion' }" href="#" @click.prevent="tab = 'recaudacion'">Recaudación</a></li>
    <li class="nav-item"><a class="nav-link" :class="{ active: tab === 'cobrar' }" href="#" @click.prevent="tab = 'cobrar'">Por cobrar ({{ porCobrar.length }})</a></li>
  </ul>

  <template v-if="tab === 'recaudacion'">
    <div class="row g-2 mb-3 align-items-end">
      <div class="col-auto"><label class="form-label small m-0">Desde</label><input v-model="desde" type="date" class="form-control" /></div>
      <div class="col-auto"><label class="form-label small m-0">Hasta</label><input v-model="hasta" type="date" class="form-control" /></div>
      <div class="col-auto"><label class="form-label small m-0">Método</label><select v-model="metodo" class="form-select"><option value="">Todos</option>
        <option>EFECTIVO</option><option>TRANSFERENCIA_BANCARIA</option><option>QR_SIMPLE</option><option>TARJETA</option><option>CHEQUE</option></select></div>
      <div class="col-auto"><label class="form-label small m-0">Estado</label><select v-model="estado" class="form-select"><option value="">Todos</option><option>VALIDADO</option><option>ANULADO</option></select></div>
      <div class="col-auto"><button class="btn btn-primary" @click="cargar"><i class="bi bi-search"></i> Consultar</button>
        <button class="btn btn-outline-secondary ms-1" @click="csv"><i class="bi bi-download"></i> CSV</button></div>
    </div>
    <div class="d-flex flex-wrap gap-2 mb-3">
      <div v-for="t in caja.totalesPorMetodo" :key="t.metodo" class="card"><div class="card-body py-2"><div class="small text-muted">{{ t.metodo }}</div><b>Bs. {{ bs(t.total) }}</b></div></div>
      <div class="card border-success"><div class="card-body py-2"><div class="small text-muted">TOTAL NETO</div><b class="text-success">Bs. {{ bs(caja.totalNeto) }}</b></div></div>
    </div>
    <div class="card"><div class="table-responsive"><table class="table table-sm align-middle m-0">
      <thead class="table-light"><tr><th>Recibo</th><th>Fecha</th><th>Pedido</th><th>Cliente</th><th>Tipo</th><th>Método</th><th class="num">Monto</th><th>Cobró</th></tr></thead>
      <tbody><tr v-for="p in caja.pagos" :key="p.pagoId" :class="{ 'text-decoration-line-through text-muted': p.estadoRecibo === 'ANULADO' }">
        <td>{{ p.codigoRecibo }}</td><td>{{ fechaHora(p.fechaHora) }}</td><td><router-link :to="'/pedidos/' + p.pedidoId">{{ p.pedidoId }}</router-link></td>
        <td>{{ p.cliente }}</td><td>{{ p.tipoPago }}</td><td>{{ p.metodoPago }}</td><td class="num">{{ bs(p.monto) }}</td><td>{{ p.cobradoPor }}</td></tr>
        <tr v-if="!caja.pagos.length"><td colspan="8" class="text-center text-muted py-3">Sin pagos en el período</td></tr></tbody>
    </table></div></div>
  </template>

  <template v-else>
    <div class="alert alert-light border">Total por cobrar: <b>Bs. {{ bs(totalSaldo()) }}</b> · Para cobrar, abra el pedido y use «Registrar pago».</div>
    <div class="card"><div class="table-responsive"><table class="table table-sm table-hover align-middle m-0">
      <thead class="table-light"><tr><th>Pedido</th><th>Cliente</th><th>Celular</th><th>Estado</th><th>Entrega</th><th class="num">Total</th><th class="num">Pagado</th><th class="num">Saldo</th></tr></thead>
      <tbody><tr v-for="p in porCobrar" :key="p.idPedido" style="cursor:pointer" @click="$router.push('/pedidos/' + p.idPedido)">
        <td class="fw-semibold">{{ p.idPedido }}</td><td>{{ p.cliente }}</td><td>{{ p.celular }}</td><td>{{ p.estadoActual }}</td><td>{{ fecha(p.fechaEntregaComprometida) }}</td>
        <td class="num">{{ bs(p.total) }}</td><td class="num">{{ bs(p.pagado) }}</td><td class="num fw-semibold text-danger">{{ bs(p.saldo) }}</td></tr>
        <tr v-if="!porCobrar.length"><td colspan="8" class="text-center text-muted py-3">No hay saldos pendientes</td></tr></tbody>
    </table></div></div>
  </template>
</template>
