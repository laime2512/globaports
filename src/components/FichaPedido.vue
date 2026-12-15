<script setup>
// Ficha de solo lectura: datos del pedido + medidas + datos técnicos. La misma que sale en la planilla impresa.
import DatosTecnicos from './DatosTecnicos.vue'
import { fecha, fechaHora, estadoTxt } from '../utils/format'
defineProps({ pedido: { type: Object, required: true } })
</script>

<template>
  <table class="mb-2 tabla-datos"><tbody>
    <tr><th>Cliente</th><td>{{ pedido.cliente }}</td><th>Celular</th><td>{{ pedido.celular }}</td></tr>
    <tr><th>Dirección</th><td colspan="3">{{ pedido.direccionEntrega }}</td></tr>
    <tr><th>Fecha de ingreso</th><td>{{ fechaHora(pedido.fechaIngreso) }}</td><th>Fecha de entrega</th><td><b>{{ fecha(pedido.fechaEntregaComprometida) || 'Por definir' }}</b></td></tr>
    <tr><th>Vendedor</th><td>{{ pedido.vendedor }}</td><th>Prioridad</th><td>{{ pedido.prioridad }}</td></tr>
    <tr><th>Zona</th><td>{{ pedido.zona }}</td><th>Estado</th><td><b>{{ estadoTxt(pedido.estadoActual) }}</b></td></tr>
  </tbody></table>
  <DatosTecnicos :pedido="pedido" />
  <div v-if="pedido.observacionesGenerales" class="mt-2 small"><b>Observaciones:</b> {{ pedido.observacionesGenerales }}</div>
</template>
