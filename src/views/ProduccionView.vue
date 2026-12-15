<script setup>
import { ref, onMounted } from 'vue'
import http, { mensajeError } from '../api/http'
import { fecha, estadoTxt, estadoColor } from '../utils/format'
import FichaPedido from '../components/FichaPedido.vue'

const cola = ref([]), error = ref('')
const PRIO = { URGENTE: 'danger', ALTA: 'warning', NORMAL: 'secondary', BAJA: 'light' }

async function cargar() {
  try { cola.value = (await http.get('/produccion/cola')).data } catch (e) { error.value = mensajeError(e) }
}
onMounted(cargar)

// ---- Ventana "ver pedido" (solo lectura, sobrepuesta) ----
const ver = ref(false), pedidoVer = ref(null), errorVer = ref('')
async function verPedido(id) {
  ver.value = true; pedidoVer.value = null; errorVer.value = ''
  try { pedidoVer.value = (await http.get('/pedidos/' + id)).data } catch (e) { errorVer.value = mensajeError(e) }
}
const cerrarVer = () => { ver.value = false; pedidoVer.value = null }
</script>

<template>
  <h4 class="mb-3">Cola de producción</h4>
  <div v-if="error" class="alert alert-danger">{{ error }}</div>
  <div class="card"><div class="table-responsive">
    <table class="table table-hover align-middle m-0">
      <thead class="table-light"><tr><th>Pedido</th><th>Cliente</th><th>Prior.</th><th>Entrega</th><th>Uds.</th><th></th></tr></thead>
      <tbody>
        <tr v-for="p in cola" :key="p.idPedido">
          <td class="fw-semibold">{{ p.idPedido }}<div v-if="p.estadoActual === 'CONTROL_CALIDAD'" class="badge text-bg-primary ms-1">Calidad</div></td>
          <td>{{ p.cliente }}</td>
          <td><span :class="['badge', 'text-bg-' + PRIO[p.prioridad]]">{{ p.prioridad }}</span></td>
          <td :class="{ 'text-danger fw-semibold': p.atrasado }">{{ fecha(p.fechaEntregaComprometida) }}</td>
          <td>{{ p.unidades }}</td>
          <td class="text-end"><button class="btn btn-sm btn-outline-primary text-nowrap" @click="verPedido(p.idPedido)"><i class="bi bi-eye"></i> Ver pedido</button></td>
        </tr>
        <tr v-if="!cola.length"><td colspan="6" class="text-center text-muted py-4">No hay pedidos en producción</td></tr>
      </tbody>
    </table></div></div>

  <!-- Ventana sobrepuesta: SOLO LECTURA. Se cierra con X, Cerrar, clic fuera o tecla Esc -->
  <div v-if="ver" class="modal d-block" style="background:rgba(0,0,0,.5)" tabindex="-1" @click.self="cerrarVer" @keydown.esc="cerrarVer">
    <div class="modal-dialog modal-xl modal-dialog-scrollable"><div class="modal-content">
      <div class="modal-header">
        <h5 class="modal-title">Pedido {{ pedidoVer?.idPedido }}
          <span v-if="pedidoVer" :class="['badge', 'ms-2', 'text-bg-' + estadoColor(pedidoVer.estadoActual)]">{{ estadoTxt(pedidoVer.estadoActual) }}</span></h5>
        <button type="button" class="btn-close" aria-label="Cerrar" @click="cerrarVer"></button>
      </div>
      <div class="modal-body ficha">
        <div v-if="errorVer" class="alert alert-danger">{{ errorVer }}</div>
        <div v-else-if="!pedidoVer" class="text-muted">Cargando…</div>
        <template v-else>
          <FichaPedido :pedido="pedidoVer" />
        </template>
      </div>
      <div class="modal-footer"><button class="btn btn-secondary" @click="cerrarVer">Cerrar</button></div>
    </div></div>
  </div>
</template>
