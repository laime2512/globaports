<script setup>
// Reporte del cotizador: todo lo registrado en la cotización (cliente, fechas, productos y cálculos).
// Se abre en una pestaña nueva. Abajo, en letra pequeña: quién imprime y cuándo.
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { usePedido } from '../components/usePedido'
import { useAuth } from '../stores/auth'
import { bs, num, fecha, fechaHora, cmAMetros, estadoTxt, estadoColor } from '../utils/format'

const id = useRoute().params.id
const { p, error } = usePedido(id)
const auth = useAuth()
const impresoPor = computed(() => auth.usuario?.nombreCompleto || '')
const impresoEn = fechaHora(new Date())

const um = (d) => (d.unidadCobro === 'ml' ? 'ml' : 'm²')
// Importe base = precio × medida. Se obtiene del subtotal para que siempre cuadre con lo guardado.
const base = (d) => Number(d.subtotal) + Number(d.descuentoSoloHoja || 0) - Number(d.costoBarnizadoAplicado || 0) - Number(d.costoInstalacionAplicado || 0)
const medidas = (d) => (d.unidadCobro === 'ml'
  ? [d.altoCm ? 'alto ' + num(cmAMetros(d.altoCm)) : '', d.anchoCm ? 'ancho ' + num(cmAMetros(d.anchoCm)) : ''].filter(Boolean).join(' · ') + ' m'
  : `${num(cmAMetros(d.altoCm))} × ${num(cmAMetros(d.anchoCm))} m`)
const redondeoAjuste = computed(() => {
  if (!p.value) return 0
  const antes = Number(p.value.subtotalProductos) + Number(p.value.comision)
  const despues = Number(p.value.totalPedido) + Number(p.value.descuentoGlobal) - Number(p.value.costoEnvio)
  return Math.round((despues - antes) * 100) / 100
})
</script>

<template>
  <div v-if="p">
    <div class="no-print text-center pt-3">
      <button class="btn btn-primary" onclick="window.print()"><i class="bi bi-printer"></i> Imprimir</button>
    </div>
    <div class="hoja ancha">
      <div class="d-flex justify-content-between align-items-center mb-2">
        <div class="cabecera-marca"><img src="/logo.png" alt="Globaports" style="height:60px" /></div>
        <div class="text-end">
          <span :class="['badge', 'fs-6', 'badge-imprimible', 'text-bg-' + estadoColor(p.estadoActual)]">{{ estadoTxt(p.estadoActual) }}</span>
          <div class="small mt-1"><b>{{ p.idPedido }}</b></div>
        </div>
      </div>
      <h1 class="text-center">REPORTE DE COTIZACIÓN</h1>

      <h6 class="mb-1">DATOS DEL CLIENTE</h6>
      <table class="mb-2 tabla-datos"><tbody>
        <tr><th>Nombre / Razón social</th><td>{{ p.cliente }}</td><th>CI / NIT</th><td>{{ p.ciNit }}</td></tr>
        <tr><th>Celular</th><td>{{ p.celular }}</td><th>Dirección</th><td>{{ p.direccionEntrega || '—' }}</td></tr>
      </tbody></table>

      <h6 class="mb-1 mt-3">DATOS DEL REGISTRO</h6>
      <table class="mb-2 tabla-datos"><tbody>
        <tr><th>Fecha de registro</th><td>{{ fechaHora(p.fechaIngreso) }}</td><th>Vendedor</th><td>{{ p.vendedor }}</td></tr>
        <tr><th>Validez de la cotización</th><td>{{ p.fechaValidezCotizacion ? 'Hasta el ' + fecha(p.fechaValidezCotizacion) : '—' }}</td>
            <th>Fecha de entrega</th><td>{{ fecha(p.fechaEntregaComprometida) || 'Por definir' }}</td></tr>
        <tr><th>Zona</th><td>{{ p.zona }}</td><th>Facturación</th><td>{{ p.conFactura ? 'Con factura (precios +13%)' : 'Sin factura' }}</td></tr>
        <tr><th>Prioridad</th><td>{{ p.prioridad }}</td><th>Envío</th><td>{{ p.requiereEnvio ? 'Sí' : 'No' }}</td></tr>
      </tbody></table>

      <h6 class="mb-1 mt-3">DETALLE DE PRODUCTOS Y CÁLCULO</h6>
      <table class="tabla-calc">
        <thead><tr>
          <th>#</th><th>Producto</th><th>Medidas</th><th>Cant.</th><th>Medida cobrada</th><th>Precio por medida</th>
          <th>Importe base</th><th>Solo hoja (−)</th><th>Barniz (+)</th><th>Instalación (+)</th><th>Subtotal Bs.</th></tr></thead>
        <tbody>
          <tr v-for="(d, i) in p.detalles" :key="d.id">
            <td>{{ i + 1 }}</td>
            <td>{{ d.categoriaCodigo }} — {{ d.especificacionItem }}<span v-if="d.soloHoja"> <i>(solo hoja)</i></span></td>
            <td>{{ medidas(d) }}</td>
            <td class="num">{{ d.cantidad }}</td>
            <td class="num">{{ num(d.medida) }} {{ um(d) }}</td>
            <td class="num">{{ bs(d.precioMedida) }}</td>
            <td class="num">{{ bs(base(d)) }}</td>
            <td class="num">{{ Number(d.descuentoSoloHoja) ? '-' + bs(d.descuentoSoloHoja) : '—' }}</td>
            <td class="num">{{ Number(d.costoBarnizadoAplicado) ? bs(d.costoBarnizadoAplicado) : '—' }}</td>
            <td class="num">{{ Number(d.costoInstalacionAplicado) ? bs(d.costoInstalacionAplicado) : '—' }}</td>
            <td class="num"><b>{{ bs(d.subtotal) }}</b></td>
          </tr>
        </tbody>
      </table>
      <p class="small text-muted mt-1 mb-0">Subtotal de línea = precio por medida × medida cobrada − solo hoja + barniz + instalación. Medidas en metros.</p>

      <div class="row mt-3">
        <div class="col-7">
          <div v-if="p.observacionesGenerales" class="small"><b>Observaciones:</b> {{ p.observacionesGenerales }}</div>
        </div>
        <div class="col-5">
          <table class="caja-total"><tbody>
            <tr><td>Suma de ítems</td><td class="num">{{ bs(p.subtotalProductos) }}</td></tr>
            <tr><td>Comisión</td><td class="num">{{ bs(p.comision) }}</td></tr>
            <tr v-if="p.redondeo"><td>Redondeo a la decena</td><td class="num">{{ bs(redondeoAjuste) }}</td></tr>
            <tr v-if="Number(p.descuentoGlobal)"><td>Descuento</td><td class="num">-{{ bs(p.descuentoGlobal) }}</td></tr>
            <tr v-if="Number(p.costoEnvio)"><td>Envío</td><td class="num">{{ bs(p.costoEnvio) }}</td></tr>
            <tr class="total"><td>TOTAL Bs.</td><td class="num">{{ bs(p.totalPedido) }}</td></tr>
            <tr><td>Pagado</td><td class="num">{{ bs(p.totalPagado) }}</td></tr>
            <tr><td>Saldo</td><td class="num"><b>{{ bs(p.saldoPendiente) }}</b></td></tr>
          </tbody></table>
        </div>
      </div>

      <div class="pie-impresion">Impreso por: {{ impresoPor }} · {{ impresoEn }}</div>
    </div>
  </div>
  <div v-else-if="error" class="alert alert-danger m-4">{{ error }}</div>
</template>
