<script setup>
import { ref, computed, onMounted } from 'vue'
import http, { mensajeError } from '../api/http'
import { bs, estadoTxt, estadoColor } from '../utils/format'
import { useAuth } from '../stores/auth'

const auth = useAuth()
const d = ref(null), error = ref('')
onMounted(async () => { try { d.value = (await http.get('/dashboard')).data } catch (e) { error.value = mensajeError(e) } })
const cant = (e) => d.value?.porEstado.find((x) => x.estado === e)?.cantidad ?? 0
const ORDEN = ['COTIZACION', 'INGRESO', 'EN_PRODUCCION', 'CONTROL_CALIDAD', 'LISTO_ENTREGA', 'ENTREGADO', 'ANULADO']
const activos = computed(() => ['INGRESO', 'EN_PRODUCCION', 'CONTROL_CALIDAD', 'LISTO_ENTREGA'].reduce((s, e) => s + cant(e), 0))
</script>

<template>
  <h4 class="mb-3">Dashboard <small class="text-muted fs-6">Hola, {{ auth.usuario?.nombreCompleto }}</small></h4>
  <div v-if="error" class="alert alert-danger">{{ error }}</div>
  <template v-if="d">
    <div class="row g-3 mb-3">
      <div class="col-6 col-lg-3"><div class="card h-100"><div class="card-body"><div class="text-muted small">Pedidos activos</div><div class="fs-3 fw-bold">{{ activos }}</div></div></div></div>
      <div class="col-6 col-lg-3"><div class="card h-100"><div class="card-body"><div class="text-muted small">Atrasados</div>
        <div class="fs-3 fw-bold" :class="d.atrasados ? 'text-danger' : ''">{{ d.atrasados }}</div></div></div></div>
      <div class="col-6 col-lg-3"><div class="card h-100"><div class="card-body"><div class="text-muted small">Por cobrar</div><div class="fs-4 fw-bold">Bs. {{ bs(d.porCobrar) }}</div></div></div></div>
      <div class="col-6 col-lg-3"><div class="card h-100"><div class="card-body"><div class="text-muted small">Ventas del mes</div><div class="fs-4 fw-bold">Bs. {{ bs(d.ventasMes) }}</div></div></div></div>
      <template v-if="d.recaudadoHoy !== null">
        <div class="col-6 col-lg-3"><div class="card h-100"><div class="card-body"><div class="text-muted small">Recaudado hoy</div><div class="fs-4 fw-bold text-success">Bs. {{ bs(d.recaudadoHoy) }}</div></div></div></div>
        <div class="col-6 col-lg-3"><div class="card h-100"><div class="card-body"><div class="text-muted small">Recaudado en el mes</div><div class="fs-4 fw-bold text-success">Bs. {{ bs(d.recaudadoMes) }}</div></div></div></div>
      </template>
    </div>
    <div class="card"><div class="card-header">Pedidos por estado</div>
      <div class="card-body d-flex flex-wrap gap-2">
        <router-link v-for="e in ORDEN" :key="e" :to="{ path: '/pedidos', query: { estado: e } }" class="text-decoration-none">
          <span :class="['badge', 'fs-6', 'text-bg-' + estadoColor(e)]">{{ estadoTxt(e) }}: {{ cant(e) }}</span></router-link>
      </div></div>
  </template>
</template>
