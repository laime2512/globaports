<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { usePedido } from '../components/usePedido'
import { bs, num, fecha, fechaLarga } from '../utils/format'

const id = useRoute().params.id
const { p, error } = usePedido(id)
const desc = (d) => `${d.categoriaCodigo} ${d.especificacionItem}${d.soloHoja ? ' (solo hoja)' : ''}`
const ml = computed(() => p.value.detalles.filter((d) => d.unidadCobro === 'ml').reduce((s, d) => s + Number(d.medida), 0))
const m2 = computed(() => p.value.detalles.filter((d) => d.unidadCobro !== 'ml').reduce((s, d) => s + Number(d.medida), 0))
</script>

<template>
  <div v-if="p">
    <div class="no-print text-center pt-3">
      <button class="btn btn-primary" onclick="window.print()"><i class="bi bi-printer"></i> Imprimir</button>
    </div>
    <div class="hoja">
      <div class="d-flex justify-content-between align-items-start mb-3">
        <div class="cabecera-marca"><img src="/logo.png" alt="Globaports" style="height:90px" /></div>
        <div class="text-end small">Tarija, {{ fechaLarga(new Date(p.fechaIngreso)) }}<br /><b>{{ p.idPedido }}</b></div>
      </div>
      <p class="m-0"><b>Nombre:</b> {{ p.cliente }}</p>
      <p><b>Ciudad / Dirección:</b> {{ p.direccionEntrega }}</p>
      <p>Presente.- Por medio de la presente, le hacemos llegar nuestra cotización:</p>
      <table>
        <thead><tr><th>Item</th><th style="width:110px">Cantidad (pz)</th><th style="width:140px">Total / M</th><th style="width:130px">Precio / T</th></tr></thead>
        <tbody>
          <tr v-for="(d, i) in p.detalles" :key="d.id">
            <td>{{ desc(d) }}</td><td class="num">{{ d.cantidad }}</td>
            <td v-if="i === 0" :rowspan="p.detalles.length" class="text-center align-middle">{{ num(ml) }} ml / {{ num(m2) }} m²</td>
            <td v-if="i === 0" :rowspan="p.detalles.length" class="text-center align-middle fs-5 fw-bold">Bs. {{ bs(p.totalPedido) }}</td>
          </tr>
        </tbody>
      </table>
      <p class="mt-2 small">{{ p.conFactura ? 'Precio con factura.' : 'Precio sin factura.' }}
        <span v-if="p.fechaValidezCotizacion"> Cotización válida hasta el {{ fecha(p.fechaValidezCotizacion) }}.</span></p>
      <div class="mt-5 small">Atentamente,<br /><b>Ejecutivo {{ p.vendedor }}</b></div>
    </div>
  </div>
  <div v-else-if="error" class="alert alert-danger m-4">{{ error }}</div>
</template>
