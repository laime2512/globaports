<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { mensajeError } from '../api/http'
import { useAuth } from '../stores/auth'
import RecorridoPedido from '../components/RecorridoPedido.vue'
import { bs, num, fecha, fechaHora, estadoTxt, estadoColor, cmAMetros } from '../utils/format'

const route = useRoute(), router = useRouter(), auth = useAuth()
const id = route.params.id
const p = ref(null), pagos = ref([]), bitacora = ref([])
const error = ref(''), ok = ref('')

// modal de cambio de estado
const mEstado = ref(null), obsEstado = ref('')
// modal de pago
const mPago = ref(false), errorPago = ref('')
const pago = ref({ metodoPago: 'EFECTIVO', monto: '', referenciaComprobante: '', bancoOrigen: '', observaciones: '' })
const METODOS = ['EFECTIVO', 'TRANSFERENCIA_BANCARIA', 'QR_SIMPLE', 'TARJETA', 'CHEQUE']

async function cargar() {
  try {
    p.value = (await http.get('/pedidos/' + id)).data
    pagos.value = (await http.get(`/pedidos/${id}/pagos`)).data
    bitacora.value = (await http.get(`/pedidos/${id}/bitacora`)).data
  } catch (e) { error.value = mensajeError(e) }
}
onMounted(cargar)

const esCotizacion = computed(() => p.value?.estadoActual === 'COTIZACION')
const editablePlanilla = computed(() => ['COTIZACION', 'INGRESO'].includes(p.value?.estadoActual))
const acciones = computed(() => (p.value?.accionesDisponibles || []).filter((e) => e !== 'INGRESO' || p.value.estadoActual === 'COTIZACION'))
// Saldo que aún se puede cobrar (nunca negativo) y validación en vivo del monto digitado
const saldo = computed(() => Math.max(Number(p.value?.saldoPendiente) || 0, 0))
const montoNum = computed(() => Number(pago.value.monto) || 0)
const excede = computed(() => montoNum.value > saldo.value + 0.001)
const exigeReferencia = computed(() => pago.value.metodoPago !== 'EFECTIVO')
const pagoValido = computed(() => montoNum.value > 0 && !excede.value
  && (!exigeReferencia.value || pago.value.referenciaComprobante.trim() !== ''))
const abrirPago = () => { errorPago.value = ''; pago.value.monto = saldo.value ? saldo.value.toFixed(2) : ''; mPago.value = true }
const puedePagar = computed(() => auth.tiene('PAGO_REGISTRAR') && p.value && saldo.value > 0 && !esCotizacion.value && p.value.estadoActual !== 'ANULADO')

async function cambiarEstado() {
  error.value = ''; ok.value = ''
  try {
    p.value = (await http.patch(`/pedidos/${id}/estado`, { nuevoEstado: mEstado.value, observaciones: obsEstado.value || undefined })).data
    ok.value = 'Estado actualizado a ' + estadoTxt(mEstado.value)
    mEstado.value = null; obsEstado.value = ''
    bitacora.value = (await http.get(`/pedidos/${id}/bitacora`)).data
  } catch (e) { error.value = mensajeError(e); mEstado.value = null }
}
async function registrarPago() {
  errorPago.value = ''
  if (!pagoValido.value) return
  try {
    await http.post('/pagos', { pedidoId: id, ...pago.value, monto: Number(pago.value.monto) })
    mPago.value = false; pago.value = { metodoPago: 'EFECTIVO', monto: '', referenciaComprobante: '', bancoOrigen: '', observaciones: '' }
    ok.value = 'Pago registrado'; await cargar()
  } catch (e) { errorPago.value = mensajeError(e); await cargar() }
}
async function anularPago(pg) {
  const motivo = window.prompt('Motivo de la anulación del recibo ' + pg.codigoRecibo)
  if (!motivo) return
  try { await http.post(`/pagos/${pg.id}/anular`, { motivo }); ok.value = 'Recibo anulado'; await cargar() }
  catch (e) { error.value = mensajeError(e) }
}
const medidaTxt = (d) => `${num(d.medida)} ${d.unidadCobro === 'ml' ? 'ml' : 'm²'}`
</script>

<template>
  <div v-if="!p && !error" class="text-muted">Cargando…</div>
  <div v-if="error" class="alert alert-danger" role="alert">{{ error }}</div>
  <div v-if="ok" class="alert alert-success py-2">{{ ok }}</div>

  <template v-if="p">
    <div class="d-flex flex-wrap justify-content-between align-items-start gap-2 mb-3">
      <div>
        <h4 class="m-0">{{ p.idPedido }} <span :class="['badge', 'estado-destacado', 'ms-2', 'text-bg-' + estadoColor(p.estadoActual)]">{{ estadoTxt(p.estadoActual) }}</span></h4>
        <div class="text-muted small">{{ fechaHora(p.fechaIngreso) }} · Vendedor: {{ p.vendedor }}
          <span v-if="p.fechaValidezCotizacion"> · Válida hasta {{ fecha(p.fechaValidezCotizacion) }}</span></div>
      </div>
      <div class="d-flex flex-wrap gap-2">
        <a :href="router.resolve(`/pedidos/${id}/reporte`).href" target="_blank" rel="noopener" class="btn btn-outline-secondary"><i class="bi bi-file-earmark-ruled"></i> Reporte cotizador</a>
        <a :href="router.resolve(`/pedidos/${id}/cotizacion`).href" target="_blank" rel="noopener" class="btn btn-outline-secondary"><i class="bi bi-printer"></i> Cotización (cliente)</a>
        <router-link v-if="editablePlanilla && auth.tiene('PEDIDO_CREAR')" :to="`/pedidos/${id}/planilla`" class="btn btn-outline-primary">
          <i class="bi bi-clipboard-check"></i> Planilla {{ p.planillaConfirmada ? '(confirmada)' : '' }}</router-link>
        <a v-else-if="p.planillaConfirmada" :href="router.resolve(`/pedidos/${id}/planilla-print`).href" target="_blank" rel="noopener" class="btn btn-outline-primary"><i class="bi bi-printer"></i> Planilla</a>
        <button v-for="e in acciones" :key="e" class="btn" :class="e === 'ANULADO' ? 'btn-outline-danger' : 'btn-success'"
                :disabled="e === 'INGRESO' && !p.planillaConfirmada" :title="e === 'INGRESO' && !p.planillaConfirmada ? 'Confirme primero la planilla' : ''"
                @click="mEstado = e; obsEstado = ''">
          {{ e === 'INGRESO' ? 'Convertir en pedido' : '→ ' + estadoTxt(e) }}</button>
      </div>
    </div>

    <div class="row g-3 mb-3">
      <div class="col-md-6"><div class="card h-100"><div class="card-body">
        <h6 class="text-muted">Cliente</h6>
        <div class="fw-semibold">{{ p.cliente }}</div>
        <div>CI/NIT {{ p.ciNit }} · Cel. {{ p.celular }}</div>
        <div class="text-muted">{{ p.direccionEntrega }}</div>
        <div class="mt-2 small">Zona: <b>{{ p.zona }}</b> · {{ p.conFactura ? 'Con factura' : 'Sin factura' }}
          <span v-if="p.fechaEntregaComprometida"> · Entrega comprometida {{ fecha(p.fechaEntregaComprometida) }}</span></div>
        <div v-if="p.observacionesGenerales" class="small text-muted mt-1">{{ p.observacionesGenerales }}</div>
      </div></div></div>
      <div class="col-md-6"><div class="card h-100"><div class="card-body">
        <div class="d-flex justify-content-between"><span>Suma de ítems</span><span class="num">{{ bs(p.subtotalProductos) }}</span></div>
        <div class="d-flex justify-content-between"><span>Comisión</span><span class="num">{{ bs(p.comision) }}</span></div>
        <div v-if="p.redondeo" class="text-muted small text-end">(redondeado a la decena)</div>
        <div v-if="Number(p.descuentoGlobal)" class="d-flex justify-content-between"><span>Descuento</span><span class="num">-{{ bs(p.descuentoGlobal) }}</span></div>
        <div v-if="Number(p.costoEnvio)" class="d-flex justify-content-between"><span>Envío</span><span class="num">{{ bs(p.costoEnvio) }}</span></div>
        <div class="d-flex justify-content-between fw-bold fs-5 border-top mt-1 pt-1"><span>Total</span><span class="num">{{ bs(p.totalPedido) }}</span></div>
        <div class="d-flex justify-content-between text-success"><span>Pagado</span><span class="num">{{ bs(p.totalPagado) }}</span></div>
        <div class="d-flex justify-content-between text-danger fw-semibold"><span>Saldo</span><span class="num">{{ bs(p.saldoPendiente) }}</span></div>
      </div></div></div>
    </div>

    <h6 class="text-muted mt-3">Detalle del pedido</h6>
    <div class="card mb-3"><div class="table-responsive">
      <table class="table table-sm m-0">
        <thead class="table-light"><tr><th>#</th><th>Ítem</th><th>Ancho m</th><th>Alto m</th><th>Cant.</th><th class="num">Medida</th><th class="num">Precio x medida</th><th>Opciones</th><th class="num">Subtotal Bs.</th></tr></thead>
        <tbody><tr v-for="(d, i) in p.detalles" :key="d.id">
          <td>{{ i + 1 }}</td><td>{{ d.categoriaCodigo }} — {{ d.especificacionItem }}</td>
          <td>{{ num(cmAMetros(d.anchoCm)) }}</td><td>{{ num(cmAMetros(d.altoCm)) }}</td><td>{{ d.cantidad }}</td>
          <td class="num">{{ medidaTxt(d) }}</td><td class="num">{{ bs(d.precioMedida) }}</td>
          <td><span v-if="d.soloHoja" class="badge text-bg-light border me-1">Solo hoja</span>
              <span v-if="d.incluyeBarnizado" class="badge text-bg-light border me-1">Barniz</span>
              <span v-if="d.incluyeInstalacion" class="badge text-bg-light border">Instal.</span></td>
          <td class="num fw-semibold">{{ bs(d.subtotal) }}</td></tr></tbody>
      </table>
    </div></div>

    <RecorridoPedido :pedido="p" :bitacora="bitacora" :pagos="pagos" />

    <div class="row g-3">
      <div class="col-12"><div class="card"><div class="card-header d-flex justify-content-between align-items-center">
        <span>Pagos</span>
        <button v-if="puedePagar" class="btn btn-sm btn-primary" @click="abrirPago"><i class="bi bi-cash"></i> Registrar pago</button></div>
        <table class="table table-sm m-0"><thead><tr><th>Recibo</th><th>Fecha</th><th>Tipo</th><th>Método</th><th class="num">Monto</th><th></th></tr></thead>
          <tbody>
            <tr v-for="g in pagos" :key="g.id" :class="{ 'text-decoration-line-through text-muted': g.estadoRecibo === 'ANULADO' }">
              <td>{{ g.codigoRecibo }}</td><td>{{ fechaHora(g.fechaPago) }}</td><td>{{ g.tipoPago }}</td><td>{{ g.metodoPago }}</td><td class="num">{{ bs(g.monto) }}</td>
              <td><button v-if="auth.tiene('PAGO_ANULAR') && g.estadoRecibo !== 'ANULADO'" class="btn btn-sm text-danger" @click="anularPago(g)" title="Anular"><i class="bi bi-x-circle"></i></button></td></tr>
            <tr v-if="!pagos.length"><td colspan="6" class="text-center text-muted">Sin pagos</td></tr>
          </tbody></table></div></div>
    </div>
  </template>

  <!-- modal estado -->
  <div v-if="mEstado" class="modal d-block" style="background:rgba(0,0,0,.4)"><div class="modal-dialog"><div class="modal-content">
    <div class="modal-header"><h6 class="modal-title">{{ mEstado === 'INGRESO' ? 'Convertir en pedido' : 'Pasar a ' + estadoTxt(mEstado) }}</h6></div>
    <div class="modal-body"><label class="form-label">Observaciones{{ mEstado === 'ANULADO' ? ' (motivo obligatorio)' : ' (opcional)' }}</label>
      <textarea v-model="obsEstado" class="form-control" rows="3"></textarea></div>
    <div class="modal-footer"><button class="btn btn-light" @click="mEstado = null">Cancelar</button>
      <button class="btn btn-primary" @click="cambiarEstado">Confirmar</button></div>
  </div></div></div>

  <!-- modal pago -->
  <div v-if="mPago" class="modal d-block" style="background:rgba(0,0,0,.4)"><div class="modal-dialog"><div class="modal-content">
    <div class="modal-header"><h6 class="modal-title">Registrar pago · {{ p?.idPedido }}</h6></div>
    <div class="modal-body row g-2">
      <div class="col-12"><div class="alert alert-light border py-2 m-0 d-flex justify-content-between">
        <span>Total Bs. {{ bs(p?.totalPedido) }} · Pagado Bs. {{ bs(p?.totalPagado) }}</span><b>Saldo Bs. {{ bs(saldo) }}</b></div></div>
      <div v-if="errorPago" class="col-12"><div class="alert alert-danger py-2 m-0">{{ errorPago }}</div></div>
      <div class="col-6"><label class="form-label">Método</label><select v-model="pago.metodoPago" class="form-select"><option v-for="m in METODOS" :key="m">{{ m }}</option></select></div>
      <div class="col-6"><label class="form-label">Monto Bs.</label>
        <div class="input-group">
          <input v-model="pago.monto" type="number" step="0.01" min="0.01" :max="saldo" class="form-control" :class="{ 'is-invalid': excede }" />
          <button class="btn btn-outline-secondary" type="button" title="Pagar todo el saldo" @click="pago.monto = saldo.toFixed(2)">Saldo</button>
        </div>
        <div v-if="excede" class="text-danger small mt-1">No puede superar el saldo (Bs. {{ bs(saldo) }})</div>
      </div>
      <div class="col-6"><label class="form-label">Referencia / comprobante<span v-if="exigeReferencia"> *</span></label>
        <input v-model="pago.referenciaComprobante" class="form-control" :class="{ 'is-invalid': exigeReferencia && !pago.referenciaComprobante.trim() }" /></div>
      <div class="col-6"><label class="form-label">Banco origen</label><input v-model="pago.bancoOrigen" class="form-control" /></div>
      <div class="col-12"><label class="form-label">Observaciones</label><input v-model="pago.observaciones" class="form-control" /></div>
    </div>
    <div class="modal-footer"><button class="btn btn-light" @click="mPago = false">Cancelar</button>
      <button class="btn btn-primary" :disabled="!pagoValido" @click="registrarPago">Registrar</button></div>
  </div></div></div>
</template>
