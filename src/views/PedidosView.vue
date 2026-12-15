<script setup>
import { ref, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import http, { mensajeError } from '../api/http'
import { bs, fecha, estadoTxt, estadoColor, ESTADOS } from '../utils/format'
import { useAuth } from '../stores/auth'

const auth = useAuth()
const filas = ref([]), pag = ref({ pagina: 0, totalPaginas: 0, totalElementos: 0 })
const route = useRoute()
const q = ref(''), estado = ref(route.query.estado || ''), tipo = ref(''), error = ref(''), cargando = ref(false)

async function cargar(pagina = 0) {
  cargando.value = true; error.value = ''
  try {
    const { data } = await http.get('/pedidos', { params: { page: pagina, size: 15, q: q.value || undefined, estado: estado.value || undefined, tipo: tipo.value || undefined } })
    filas.value = data.contenido; pag.value = data
  } catch (e) { error.value = mensajeError(e) } finally { cargando.value = false }
}
let t
watch(q, () => { clearTimeout(t); t = setTimeout(() => cargar(0), 350) })
watch([estado, tipo], () => cargar(0))
onMounted(() => cargar())
</script>

<template>
  <div class="d-flex justify-content-between align-items-center mb-3">
    <h4 class="m-0">Pedidos y Cotizaciones</h4>
    <router-link v-if="auth.tiene('PEDIDO_CREAR')" to="/pedidos/nuevo" class="btn btn-primary"><i class="bi bi-plus-lg"></i> Nueva cotización</router-link>
  </div>
  <div class="row g-2 mb-3">
    <div class="col-md-5"><input v-model="q" class="form-control" placeholder="Buscar por código o cliente…" /></div>
    <div class="col-md-3">
      <select v-model="estado" class="form-select"><option value="">Todos los estados</option>
        <option v-for="(v, k) in ESTADOS" :key="k" :value="k">{{ v[0] }}</option></select>
    </div>
    <div class="col-md-2">
      <select v-model="tipo" class="form-select"><option value="">Todos</option><option value="COTIZACION">Cotizaciones</option><option value="PEDIDO">Pedidos</option></select>
    </div>
  </div>
  <div v-if="error" class="alert alert-danger">{{ error }}</div>
  <div class="card"><div class="table-responsive">
    <table class="table table-hover align-middle m-0">
      <thead class="table-light"><tr><th>Código</th><th>Fecha</th><th>Cliente</th><th>Estado</th><th>Pago</th><th class="num">Total Bs.</th><th class="num">Saldo Bs.</th></tr></thead>
      <tbody>
        <tr v-for="p in filas" :key="p.idPedido" style="cursor:pointer" @click="$router.push('/pedidos/' + p.idPedido)">
          <td class="fw-semibold">{{ p.idPedido }}</td>
          <td>{{ fecha(p.fechaIngreso) }}</td>
          <td>{{ p.cliente }}</td>
          <td><span :class="['badge', 'text-bg-' + estadoColor(p.estadoActual)]">{{ estadoTxt(p.estadoActual) }}</span></td>
          <td><small>{{ p.estadoPago }}</small></td>
          <td class="num">{{ bs(p.totalPedido) }}</td>
          <td class="num">{{ bs(p.saldoPendiente) }}</td>
        </tr>
        <tr v-if="!filas.length && !cargando"><td colspan="7" class="text-center text-muted py-4">Sin resultados</td></tr>
      </tbody>
    </table>
  </div></div>
  <div class="d-flex justify-content-between align-items-center mt-2">
    <small class="text-muted">{{ pag.totalElementos }} registros</small>
    <div class="btn-group">
      <button class="btn btn-outline-secondary btn-sm" :disabled="pag.pagina <= 0" @click="cargar(pag.pagina - 1)">‹</button>
      <button class="btn btn-outline-secondary btn-sm" disabled>{{ pag.pagina + 1 }} / {{ Math.max(pag.totalPaginas, 1) }}</button>
      <button class="btn btn-outline-secondary btn-sm" :disabled="pag.pagina + 1 >= pag.totalPaginas" @click="cargar(pag.pagina + 1)">›</button>
    </div>
  </div>
</template>
