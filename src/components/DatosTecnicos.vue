<script setup>
// Dos tablas de solo lectura: (1) medidas de los ítems y (2) datos técnicos.
// Se usa en la planilla impresa y en la ventana "ver pedido" de Producción.
import { num } from '../utils/format'
defineProps({ pedido: { type: Object, required: true } })
const desc = (d) => `${d.categoriaCodigo} ${d.especificacionItem}${d.soloHoja ? ' (solo hoja)' : ''}${d.incluyeBarnizado ? ' · BARNIZ' : ''}${d.incluyeInstalacion ? ' · INSTAL.' : ''}`
const item = (d) => `${d.categoriaCodigo} ${d.especificacionItem}`
// "Detalle" reúne las notas del taller y, si los hay, los herrajes
const detalle = (d) => [d.notasTecnicasTaller, d.incluyeCerradura ? 'Cerradura' : '', d.detalleHerrajes].filter(Boolean).join(' · ')
</script>

<template>
  <h6 class="mt-3 mb-1">MEDIDAS DE ITEMS</h6>
  <table class="table table-sm align-middle tabla-tec">
    <thead><tr><th>Nro.</th><th>Item</th><th>Cant.</th><th>Alto cm.</th><th>Ancho cm.</th><th>Muro cm.</th><th>Espesor mm.</th></tr></thead>
    <tbody>
      <tr v-for="(d, i) in pedido.detalles" :key="'m' + d.id">
        <td>{{ i + 1 }}</td><td>{{ desc(d) }}</td><td class="num">{{ d.cantidad }}</td>
        <td class="num">{{ num(d.altoCm) }}</td><td class="num">{{ num(d.anchoCm) }}</td>
        <td class="num">{{ num(d.muroJambaCm) }}</td><td class="num">{{ num(d.espesorHojaMm) }}</td>
      </tr>
    </tbody>
  </table>

  <h6 class="mt-3 mb-1">DATOS TÉCNICOS</h6>
  <table class="table table-sm align-middle tabla-tec">
    <thead><tr><th>Nro.</th><th>Item</th><th>Modelo</th><th>Color / acabado</th><th>Apertura</th><th>Detalle</th></tr></thead>
    <tbody>
      <tr v-for="(d, i) in pedido.detalles" :key="'t' + d.id">
        <td>{{ i + 1 }}</td><td>{{ item(d) }}</td><td>{{ d.modeloDiseno || '—' }}</td><td>{{ d.colorAcabado || '—' }}</td>
        <td>{{ d.sentidoApertura || '—' }}</td><td>{{ detalle(d) || '—' }}</td>
      </tr>
    </tbody>
  </table>
</template>
