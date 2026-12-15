<script setup>
import { ref, watch } from 'vue'
import http, { mensajeError } from '../api/http'

const props = defineProps({ modelValue: Object })
const emit = defineEmits(['update:modelValue'])
const q = ref(''), resultados = ref([]), error = ref(''), nuevo = ref(false)
const f = ref({ ciNit: '', nombres: '', apellidoPaterno: '', celular: '', direccionObra: '', tipoCliente: 'Personal' })

let t
watch(q, (v) => {
  clearTimeout(t)
  if (v.trim().length < 2) { resultados.value = []; return }
  t = setTimeout(async () => {
    try { resultados.value = (await http.get('/clientes', { params: { q: v.trim() } })).data.slice(0, 8) }
    catch (e) { error.value = mensajeError(e) }
  }, 300)
})
function elegir(c) { emit('update:modelValue', c); resultados.value = []; q.value = '' }
async function crear() {
  error.value = ''
  try { elegir((await http.post('/clientes', f.value)).data); nuevo.value = false }
  catch (e) { error.value = mensajeError(e) }
}
</script>

<template>
  <div>
    <div v-if="props.modelValue" class="alert alert-light border d-flex justify-content-between align-items-center py-2 mb-0">
      <div>
        <strong>{{ props.modelValue.nombreCompleto }}</strong>
        <span class="text-muted ms-2">CI/NIT {{ props.modelValue.ciNit }} · Cel. {{ props.modelValue.celular }}</span>
        <div class="small text-muted">{{ props.modelValue.direccionObra }}</div>
      </div>
      <button class="btn btn-sm btn-outline-secondary no-print" @click="emit('update:modelValue', null)">Cambiar</button>
    </div>
    <div v-else>
      <div class="input-group">
        <input v-model="q" class="form-control" placeholder="Buscar cliente por nombre, CI/NIT o celular…" />
        <button class="btn btn-outline-primary" type="button" @click="nuevo = !nuevo"><i class="bi bi-person-plus"></i> Nuevo</button>
      </div>
      <div v-if="resultados.length" class="list-group position-absolute shadow" style="z-index:20;min-width:420px">
        <button v-for="c in resultados" :key="c.id" type="button" class="list-group-item list-group-item-action" @click="elegir(c)">
          {{ c.nombreCompleto }} <small class="text-muted">· {{ c.ciNit }} · {{ c.celular }}</small>
        </button>
      </div>
      <div v-if="nuevo" class="card card-body mt-2">
        <div class="row g-2">
          <div class="col-md-3"><input v-model="f.ciNit" class="form-control" placeholder="CI / NIT *" /></div>
          <div class="col-md-5"><input v-model="f.nombres" class="form-control" placeholder="Nombres / Razón social *" /></div>
          <div class="col-md-4"><input v-model="f.apellidoPaterno" class="form-control" placeholder="Apellido paterno" /></div>
          <div class="col-md-3"><input v-model="f.celular" class="form-control" placeholder="Celular *" /></div>
          <div class="col-md-6"><input v-model="f.direccionObra" class="form-control" placeholder="Dirección / ciudad" /></div>
          <div class="col-md-3"><select v-model="f.tipoCliente" class="form-select"><option>Personal</option><option>Empresa</option><option>Constructora</option></select></div>
        </div>
        <div class="mt-2"><button class="btn btn-success btn-sm" type="button" @click="crear">Guardar cliente</button></div>
      </div>
      <div v-if="error" class="text-danger small mt-1">{{ error }}</div>
    </div>
  </div>
</template>
