<script setup>
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { mensajeError } from '../api/http'
import { usePedido } from '../components/usePedido'
import { bs } from '../utils/format'

const route = useRoute(), router = useRouter(), id = route.params.id
const { p, error } = usePedido(id)
const items = ref([]), msg = ref(''), guardando = ref(false)

watch(p, (v) => {
  if (!v) return
  items.value = v.detalles.map((d) => ({ ...d, _alto: Number(d.altoCm), _ancho: Number(d.anchoCm), _muro: Number(d.muroJambaCm || 0) }))
})

async function enviar(confirmar) {
  error.value = ''; msg.value = ''; guardando.value = true
  try {
    const body = {
      confirmar,
      items: items.value.map((d) => ({
        detalleId: d.id, altoCm: d._alto, anchoCm: d._ancho, muroJambaCm: d._muro,
        modeloDiseno: d.modeloDiseno || undefined, colorAcabado: d.colorAcabado || undefined,
        sentidoApertura: d.sentidoApertura || undefined, ubicacionAmbiente: d.ubicacionAmbiente || undefined,
        detalleHerrajes: d.detalleHerrajes || undefined, notasTecnicasTaller: d.notasTecnicasTaller || undefined
      }))
    }
    p.value = (await http.put(`/pedidos/${id}/planilla`, body)).data
    msg.value = confirmar ? 'Planilla confirmada.' : 'Planilla guardada.'
    if (confirmar) router.push('/pedidos/' + id)
  } catch (e) { error.value = mensajeError(e) } finally { guardando.value = false }
}
</script>

<template>
  <div v-if="p">
    <div class="d-flex justify-content-between align-items-center mb-3">
      <h4 class="m-0">Planilla de confirmación · {{ p.idPedido }}</h4>
      <router-link :to="'/pedidos/' + id" class="btn btn-light">Volver</router-link>
    </div>
    <div v-if="error" class="alert alert-danger">{{ error }}</div>
    <div v-if="msg" class="alert alert-success py-2">{{ msg }}</div>
    <div class="alert alert-info py-2 small">Verifique las medidas finales de obra <b>en centímetros</b>. Si cambian, el precio se recalcula (se cobra por m² / ml).</div>

    <div class="card mb-3"><div class="card-body py-2"><b>{{ p.cliente }}</b> · {{ p.direccionEntrega }} · Cel. {{ p.celular }}</div></div>

    <div class="card mb-3"><div class="table-responsive">
      <table class="table table-sm align-middle m-0">
        <thead class="table-light"><tr><th>#</th><th>Ítem</th><th>Cant.</th><th>Alto cm</th><th>Ancho cm</th><th>Muro cm</th><th>Modelo</th><th>Color</th><th>Sentido</th><th>Detalle</th></tr></thead>
        <tbody><tr v-for="(d, i) in items" :key="d.id">
          <td>{{ i + 1 }}</td><td style="min-width:200px">{{ d.categoriaCodigo }} {{ d.especificacionItem }}
            <span v-if="d.soloHoja" class="badge text-bg-light border">solo hoja</span>
            <span v-if="d.incluyeBarnizado" class="badge text-bg-light border">BAR.</span>
            <span v-if="d.incluyeInstalacion" class="badge text-bg-light border">INST.</span></td>
          <td>{{ d.cantidad }}</td>
          <td><input v-model.number="d._alto" type="number" step="0.01" min="0" class="form-control form-control-sm" style="width:90px" /></td>
          <td><input v-model.number="d._ancho" type="number" step="0.01" min="0" class="form-control form-control-sm" style="width:90px" /></td>
          <td><input v-model.number="d._muro" type="number" step="0.01" min="0" class="form-control form-control-sm" style="width:80px" /></td>
          <td><input v-model="d.modeloDiseno" class="form-control form-control-sm" /></td>
          <td><input v-model="d.colorAcabado" class="form-control form-control-sm" /></td>
          <td><input v-model="d.sentidoApertura" class="form-control form-control-sm" placeholder="Izq./Der." /></td>
          <td><input v-model="d.notasTecnicasTaller" class="form-control form-control-sm" style="min-width:160px" /></td>
        </tr></tbody>
      </table>
    </div></div>

    <div class="d-flex flex-wrap gap-2 align-items-center">
      <button class="btn btn-outline-primary" :disabled="guardando" @click="enviar(false)"><i class="bi bi-save"></i> Guardar</button>
      <button class="btn btn-success" :disabled="guardando" @click="enviar(true)"><i class="bi bi-check2-circle"></i> Guardar y confirmar</button>
      <a :href="router.resolve(`/pedidos/${id}/planilla-print`).href" target="_blank" rel="noopener" class="btn btn-outline-secondary"><i class="bi bi-printer"></i> Imprimir planilla</a>
      <span class="ms-auto fw-semibold">Total actual: Bs. {{ bs(p.totalPedido) }}</span>
    </div>
  </div>
  <div v-else-if="error" class="alert alert-danger">{{ error }}</div>
</template>
