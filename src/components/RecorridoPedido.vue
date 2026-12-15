<script setup>
import { computed, ref } from 'vue'
import { fechaHora, estadoTxt, bs } from '../utils/format'

// Recorrido completo del pedido: pasos de estado (con fecha, responsable y tiempo en cada etapa),
// y línea de tiempo de eventos (cambios de estado + pagos).
const verRecorrido = ref(true), verHistorial = ref(false)   // el historial arranca comprimido
const props = defineProps({ pedido: Object, bitacora: Array, pagos: Array })

const FLUJO = ['COTIZACION', 'INGRESO', 'EN_PRODUCCION', 'CONTROL_CALIDAD', 'LISTO_ENTREGA', 'ENTREGADO']
const ICONO = { COTIZACION: 'bi-file-earmark-text', INGRESO: 'bi-box-arrow-in-down', EN_PRODUCCION: 'bi-hammer', CONTROL_CALIDAD: 'bi-patch-check',
  LISTO_ENTREGA: 'bi-box-seam', ENTREGADO: 'bi-truck', ANULADO: 'bi-x-lg' }

const t = (v) => (v ? new Date(v).getTime() : null)
const ahora = () => Date.now()

function duracion(ms) {
  if (ms === null || ms === undefined || ms < 0) return ''
  const min = Math.round(ms / 60000)
  if (min < 60) return `${min} min`
  const h = Math.floor(min / 60)
  if (h < 24) return `${h} h`
  const d = Math.floor(h / 24)
  return `${d} d ${h % 24} h`
}

const eventos = computed(() => [...(props.bitacora || [])].sort((a, b) => t(a.fechaHora) - t(b.fechaHora)))
const anulado = computed(() => props.pedido?.estadoActual === 'ANULADO')

const pasos = computed(() => {
  const p = props.pedido
  if (!p) return []
  const actual = p.estadoActual
  const idxActual = FLUJO.indexOf(actual)
  const huboCotizacion = eventos.value.some((e) => e.estadoNuevo === 'COTIZACION') || actual === 'COTIZACION'
  const lista = FLUJO.filter((e) => e !== 'COTIZACION' || huboCotizacion)
  const res = lista.map((e) => {
    const evs = eventos.value.filter((x) => x.estadoNuevo === e)
    const primero = evs[0]
    const siguienteEv = eventos.value.find((x) => x.estadoAnterior === e && t(x.fechaHora) >= (t(primero?.fechaHora) ?? Infinity))
    const inicio = t(primero?.fechaHora)
    let fin = siguienteEv ? t(siguienteEv.fechaHora) : null
    let estado = 'pendiente'
    if (anulado.value) estado = primero ? 'hecho' : 'pendiente'
    else if (FLUJO.indexOf(e) < idxActual && primero) estado = 'hecho'
    else if (e === actual) estado = 'actual'
    else if (FLUJO.indexOf(e) < idxActual) estado = 'hecho'
    const enCurso = estado === 'actual' && !p.estadoActual.match(/ENTREGADO/)
    const dur = inicio ? (fin ?? (enCurso ? ahora() : null)) - inicio : null
    const reprocesos = e === 'EN_PRODUCCION' ? evs.length - 1 : 0
    return { estado: e, clase: estado, fecha: primero?.fechaHora, usuario: primero?.usuario,
      tiempo: e === 'ENTREGADO' ? '' : duracion(dur), enCurso, reprocesos }
  })
  if (anulado.value) {
    const ev = eventos.value.find((x) => x.estadoNuevo === 'ANULADO')
    res.push({ estado: 'ANULADO', clase: 'anulado', fecha: ev?.fechaHora, usuario: ev?.usuario, tiempo: '', enCurso: false, reprocesos: 0 })
  }
  return res
})

const resumen = computed(() => {
  const p = props.pedido
  if (!p) return null
  const inicio = t(p.fechaIngreso)
  const final = p.fechaEntregaReal ? t(p.fechaEntregaReal) : anulado.value ? t(eventos.value.at(-1)?.fechaHora) : ahora()
  const comprometida = p.fechaEntregaComprometida ? new Date(p.fechaEntregaComprometida + 'T23:59:59').getTime() : null
  let plazo = null
  if (comprometida && !['ENTREGADO', 'ANULADO', 'COTIZACION'].includes(p.estadoActual)) {
    const dias = Math.ceil((comprometida - ahora()) / 86400000)
    plazo = dias >= 0 ? { txt: dias === 0 ? 'Vence hoy' : `Faltan ${dias} d para la entrega`, malo: dias === 0 } : { txt: `Atrasado ${-dias} d`, malo: true }
  }
  return { total: duracion(final - inicio), plazo }
})

// línea de tiempo cronológica (estados y pagos)
const linea = computed(() => {
  const l = []
  for (const b of eventos.value) {
    l.push({ cuando: b.fechaHora, tipo: 'estado', icono: ICONO[b.estadoNuevo] || 'bi-circle',
      titulo: b.estadoAnterior ? `${estadoTxt(b.estadoAnterior)} → ${estadoTxt(b.estadoNuevo)}` : `Creado como ${estadoTxt(b.estadoNuevo)}`,
      detalle: b.observaciones, quien: b.usuario + (b.rolEjecutor ? ` (${b.rolEjecutor})` : '') })
  }
  for (const g of props.pagos || []) {
    const anul = g.estadoRecibo === 'ANULADO'
    l.push({ cuando: g.fechaPago, tipo: anul ? 'anulado' : 'pago', icono: 'bi-cash-coin',
      titulo: `${g.tipoPago === 'DEVOLUCION' ? 'Devolución' : 'Pago'} ${g.codigoRecibo}: Bs. ${bs(g.monto)} (${g.metodoPago})${anul ? ' — ANULADO' : ''}`,
      detalle: g.observaciones, quien: g.usuarioCobro || g.cobradoPor || '' })
  }
  return l.filter((x) => x.cuando).sort((a, b) => t(a.cuando) - t(b.cuando))
})
const COLOR = { estado: 'text-bg-dark', pago: 'text-bg-success', anulado: 'text-bg-danger' }
</script>

<template>
  <div class="card mb-3 card-colapsable">
    <div class="card-header d-flex justify-content-between align-items-center flex-wrap gap-2" @click="verRecorrido = !verRecorrido">
      <span><i class="bi me-1" :class="verRecorrido ? 'bi-chevron-down' : 'bi-chevron-right'"></i><i class="bi bi-signpost-split me-1"></i> Estado y recorrido del pedido</span>
      <span v-if="resumen" class="small">
        <span class="text-muted">Tiempo total: <b>{{ resumen.total }}</b></span>
        <span v-if="resumen.plazo" class="badge ms-2" :class="resumen.plazo.malo ? 'text-bg-danger' : 'text-bg-light border'">{{ resumen.plazo.txt }}</span>
      </span>
    </div>
    <div v-show="verRecorrido" class="card-body">
      <div class="recorrido">
        <div v-for="s in pasos" :key="s.estado" class="paso" :class="[s.clase]">
          <div class="punto"><i class="bi" :class="s.clase === 'hecho' ? 'bi-check-lg' : ICONO[s.estado]"></i></div>
          <div class="nombre">{{ estadoTxt(s.estado) }}</div>
          <div class="meta" v-if="s.fecha">{{ fechaHora(s.fecha) }}<br />{{ s.usuario }}</div>
          <div class="meta" v-else>—</div>
          <div class="meta" v-if="s.tiempo"><i class="bi bi-clock"></i> {{ s.tiempo }}{{ s.enCurso ? ' (en curso)' : '' }}</div>
          <div class="meta text-danger" v-if="s.reprocesos > 0">{{ s.reprocesos }} reproceso(s)</div>
        </div>
      </div>

    </div>
  </div>

  <div class="card mb-3 card-colapsable">
    <div class="card-header" @click="verHistorial = !verHistorial">
      <i class="bi me-1" :class="verHistorial ? 'bi-chevron-down' : 'bi-chevron-right'"></i><i class="bi bi-clock-history me-1"></i> Historial completo
      <span class="badge text-bg-light border ms-1">{{ linea.length }}</span></div>
    <ul v-show="verHistorial" class="list-group list-group-flush small" style="max-height:320px;overflow:auto">
      <li v-for="(ev, i) in linea" :key="i" class="list-group-item d-flex gap-2">
        <span class="badge rounded-pill align-self-start" :class="COLOR[ev.tipo]"><i class="bi" :class="ev.icono"></i></span>
        <div class="flex-grow-1">
          <div><b>{{ ev.titulo }}</b></div>
          <div class="text-muted">{{ fechaHora(ev.cuando) }}<span v-if="ev.quien"> · {{ ev.quien }}</span></div>
          <div v-if="ev.detalle">{{ ev.detalle }}</div>
        </div>
      </li>
      <li v-if="!linea.length" class="list-group-item text-muted">Sin eventos</li>
    </ul>
  </div>
</template>
