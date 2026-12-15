<script setup>
import { useRoute } from 'vue-router'
import { usePedido } from '../components/usePedido'
import FichaPedido from '../components/FichaPedido.vue'
import { fechaLarga, estadoTxt, estadoColor } from '../utils/format'

const id = useRoute().params.id
const { p, error } = usePedido(id)
</script>

<template>
  <div v-if="p">
    <div class="no-print text-center pt-3">
      <button class="btn btn-primary" onclick="window.print()"><i class="bi bi-printer"></i> Imprimir</button>
    </div>
    <div class="hoja">
      <div class="d-flex justify-content-between align-items-center mb-2">
        <div class="cabecera-marca"><img src="/logo.png" alt="Globaports" style="height:60px" /></div>
        <span :class="['badge', 'fs-6', 'badge-imprimible', 'text-bg-' + estadoColor(p.estadoActual)]">{{ estadoTxt(p.estadoActual) }}</span>
      </div>
      <h1 class="text-center">PLANILLA TÉCNICA <small class="text-muted fs-6">{{ p.idPedido }}</small></h1>
      <FichaPedido :pedido="p" />
      <div class="row mt-4 text-center">
        <div class="col-4"><div class="firma">Firma<br />Cliente: {{ p.cliente }}<br />Fecha:</div></div>
        <div class="col-4"><div class="firma">Firma<br />M. de Obra<br />Fecha:</div></div>
        <div class="col-4"><div class="firma">Firma<br />Ejv. de Venta: {{ p.vendedor }}<br />Fecha: {{ fechaLarga() }}</div></div>
      </div>
    </div>
  </div>
  <div v-else-if="error" class="alert alert-danger m-4">{{ error }}</div>
</template>
