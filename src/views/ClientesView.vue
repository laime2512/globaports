<script setup>
import { ref, onMounted, watch } from 'vue'
import { useRouter } from 'vue-router'
import http, { mensajeError } from '../api/http'
import { useAuth } from '../stores/auth'

const auth = useAuth(), router = useRouter()
const filas = ref([]), q = ref(''), error = ref(''), ok = ref('')
const puedeEditar = () => auth.tiene('CLIENTE_GESTIONAR')
const puedeCotizar = () => auth.tiene('PEDIDO_CREAR')

async function cargar() {
  try { filas.value = (await http.get('/clientes', { params: { q: q.value || undefined } })).data } catch (e) { error.value = mensajeError(e) }
}
let t
watch(q, () => { clearTimeout(t); t = setTimeout(cargar, 300) })
onMounted(cargar)

// ---- Ventana de alta / edición ----
const VACIO = { ciNit: '', nombres: '', apellidoPaterno: '', apellidoMaterno: '', razonSocial: '', celular: '', telefonoAlternativo: '', email: '', direccionObra: '', tipoCliente: 'Personal' }
const form = ref(null), editandoId = ref(null), errorForm = ref(''), guardando = ref(false)
const nuevo = () => { editandoId.value = null; form.value = { ...VACIO }; errorForm.value = '' }
const editar = (c) => {
  editandoId.value = c.id; errorForm.value = ''
  form.value = Object.fromEntries(Object.keys(VACIO).map((k) => [k, c[k] ?? VACIO[k]]))
}
const cerrar = () => { form.value = null }
const valido = () => form.value.ciNit.trim() && form.value.nombres.trim() && form.value.celular.trim()

async function guardar() {
  errorForm.value = ''
  if (!valido()) { errorForm.value = 'CI/NIT, nombres y celular son obligatorios'; return }
  // los campos vacíos se envían como null para no guardar cadenas en blanco
  const cuerpo = Object.fromEntries(Object.entries(form.value).map(([k, v]) => [k, typeof v === 'string' && v.trim() === '' ? null : v]))
  guardando.value = true
  try {
    if (editandoId.value) await http.put('/clientes/' + editandoId.value, cuerpo)
    else await http.post('/clientes', cuerpo)
    ok.value = editandoId.value ? 'Cliente actualizado' : 'Cliente creado'
    cerrar(); await cargar()
  } catch (e) { errorForm.value = mensajeError(e) } finally { guardando.value = false }
}
const cotizar = (c) => router.push({ path: '/pedidos/nuevo', query: { cliente: c.id } })
</script>

<template>
  <div class="d-flex justify-content-between align-items-center mb-3">
    <h4 class="m-0">Clientes</h4>
    <button v-if="puedeEditar()" class="btn btn-primary" @click="nuevo"><i class="bi bi-person-plus"></i> Nuevo cliente</button>
  </div>
  <div v-if="error" class="alert alert-danger">{{ error }}</div>
  <div v-if="ok" class="alert alert-success py-2" @click="ok = ''">{{ ok }}</div>
  <input v-model="q" class="form-control mb-3" placeholder="Buscar por nombre, CI/NIT o celular…" />
  <div class="card"><div class="table-responsive"><table class="table table-sm table-hover align-middle m-0">
    <thead class="table-light"><tr><th>Nombre</th><th>CI/NIT</th><th>Celular</th><th>Tipo</th><th>Dirección</th><th class="text-end">Acciones</th></tr></thead>
    <tbody>
      <tr v-for="c in filas" :key="c.id">
        <td>{{ c.nombreCompleto }}</td><td>{{ c.ciNit }}</td><td>{{ c.celular }}</td><td>{{ c.tipoCliente }}</td><td>{{ c.direccionObra }}</td>
        <td class="text-end text-nowrap">
          <button v-if="puedeEditar()" class="btn btn-sm btn-outline-secondary me-1" title="Editar cliente" @click="editar(c)"><i class="bi bi-pencil"></i> Editar</button>
          <button v-if="puedeCotizar()" class="btn btn-sm btn-primary" title="Hacer una cotización para este cliente" @click="cotizar(c)"><i class="bi bi-calculator"></i> Cotizar</button>
        </td>
      </tr>
      <tr v-if="!filas.length"><td colspan="6" class="text-center text-muted py-4">Sin resultados</td></tr>
    </tbody>
  </table></div></div>

  <!-- ventana alta / edición -->
  <div v-if="form" class="modal d-block" style="background:rgba(0,0,0,.5)" @click.self="cerrar">
    <div class="modal-dialog modal-lg"><div class="modal-content">
      <div class="modal-header"><h5 class="modal-title">{{ editandoId ? 'Editar cliente' : 'Nuevo cliente' }}</h5>
        <button type="button" class="btn-close" aria-label="Cerrar" @click="cerrar"></button></div>
      <div class="modal-body">
        <div v-if="errorForm" class="alert alert-danger py-2">{{ errorForm }}</div>
        <div class="row g-2">
          <div class="col-md-4"><label class="form-label small mb-0">CI / NIT *</label><input v-model="form.ciNit" class="form-control" /></div>
          <div class="col-md-8"><label class="form-label small mb-0">Nombres / Razón social *</label><input v-model="form.nombres" class="form-control" /></div>
          <div class="col-md-6"><label class="form-label small mb-0">Apellido paterno</label><input v-model="form.apellidoPaterno" class="form-control" /></div>
          <div class="col-md-6"><label class="form-label small mb-0">Apellido materno</label><input v-model="form.apellidoMaterno" class="form-control" /></div>
          <div class="col-md-6"><label class="form-label small mb-0">Celular *</label><input v-model="form.celular" class="form-control" /></div>
          <div class="col-md-6"><label class="form-label small mb-0">Teléfono alternativo</label><input v-model="form.telefonoAlternativo" class="form-control" /></div>
          <div class="col-md-8"><label class="form-label small mb-0">Correo electrónico</label><input v-model="form.email" type="email" class="form-control" /></div>
          <div class="col-md-4"><label class="form-label small mb-0">Tipo</label>
            <select v-model="form.tipoCliente" class="form-select"><option>Personal</option><option>Empresa</option><option>Constructora</option></select></div>
          <div class="col-12"><label class="form-label small mb-0">Dirección / obra</label><input v-model="form.direccionObra" class="form-control" /></div>
        </div>
        <div class="small text-muted mt-2">Los cambios no modifican las cotizaciones ya emitidas: estas conservan los datos con que se registraron.</div>
      </div>
      <div class="modal-footer">
        <button class="btn btn-light" @click="cerrar">Cancelar</button>
        <button class="btn btn-primary" :disabled="guardando" @click="guardar">{{ guardando ? 'Guardando…' : 'Guardar' }}</button>
      </div>
    </div></div>
  </div>
</template>
