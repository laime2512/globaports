<script setup>
import { ref, computed, onMounted } from 'vue'
import http, { mensajeError } from '../api/http'
import { fechaHora } from '../utils/format'

const tab = ref('usuarios')
const usuarios = ref([]), roles = ref([]), cat = ref({ permisos: [], menus: [] })
const error = ref(''), ok = ref('')

// usuario (crear / editar)
const form = ref(null), editId = ref(null)
const vacio = () => ({ ci: '', nombres: '', apellidoPaterno: '', apellidoMaterno: '', email: '', telefono: '', rolId: null, areaAsignada: '', username: '', password: '' })

// roles
const rolSel = ref(null), permSel = ref(new Set()), menuSel = ref(new Set())

async function cargar() {
  try {
    usuarios.value = (await http.get('/usuarios')).data
    roles.value = (await http.get('/roles')).data
    cat.value = (await http.get('/roles/catalogos')).data
  } catch (e) { error.value = mensajeError(e) }
}
onMounted(cargar)

function nuevo() { form.value = vacio(); editId.value = null; error.value = ''; ok.value = '' }
function editar(u) { form.value = { ...u, apellidoMaterno: u.apellidoMaterno || '', email: u.email || '', telefono: u.telefono || '', password: '' }; editId.value = u.id; error.value = ''; ok.value = '' }
async function guardar() {
  error.value = ''; ok.value = ''
  try {
    const b = { ...form.value }
    if (editId.value) { delete b.username; delete b.password; await http.put('/usuarios/' + editId.value, b) }
    else await http.post('/usuarios', b)
    form.value = null; ok.value = 'Usuario guardado'; await cargar()
  } catch (e) { error.value = mensajeError(e) }
}
async function estado(u, e) {
  error.value = ''
  try { await http.patch(`/usuarios/${u.id}/estado`, { estado: e }); await cargar() } catch (x) { error.value = mensajeError(x) }
}
async function reset(u) {
  const p = window.prompt(`Nueva contraseña temporal para ${u.username} (mínimo 8 caracteres). El usuario deberá cambiarla al ingresar.`)
  if (!p) return
  error.value = ''; ok.value = ''
  try { await http.post(`/usuarios/${u.id}/reset-password`, { password: p }); ok.value = 'Contraseña restablecida' } catch (x) { error.value = mensajeError(x) }
}

function elegirRol(r) {
  rolSel.value = r; permSel.value = new Set(r.permisos); menuSel.value = new Set(r.menus); error.value = ''; ok.value = ''
}
function alternar(set, v) { set.has(v) ? set.delete(v) : set.add(v); }
const permisosPorModulo = computed(() => {
  const m = {}
  for (const p of cat.value.permisos) (m[p.modulo] ||= []).push(p)
  return m
})
async function guardarRol() {
  error.value = ''; ok.value = ''
  try {
    const { data } = await http.put(`/roles/${rolSel.value.id}/accesos`, { permisos: [...permSel.value], menus: [...menuSel.value] })
    ok.value = 'Accesos guardados. Cada usuario los verá al volver a iniciar sesión.'
    await cargar(); elegirRol(data)
  } catch (e) { error.value = mensajeError(e) }
}
</script>

<template>
  <h4 class="mb-3">Usuarios y roles</h4>
  <div v-if="error" class="alert alert-danger">{{ error }}</div>
  <div v-if="ok" class="alert alert-success py-2">{{ ok }}</div>
  <ul class="nav nav-tabs mb-3">
    <li class="nav-item"><a class="nav-link" :class="{ active: tab === 'usuarios' }" href="#" @click.prevent="tab = 'usuarios'">Usuarios</a></li>
    <li class="nav-item"><a class="nav-link" :class="{ active: tab === 'roles' }" href="#" @click.prevent="tab = 'roles'">Roles y permisos</a></li>
  </ul>

  <template v-if="tab === 'usuarios'">
    <button class="btn btn-primary mb-3" @click="nuevo"><i class="bi bi-person-plus"></i> Nuevo usuario</button>
    <div class="card"><div class="table-responsive"><table class="table table-sm align-middle m-0">
      <thead class="table-light"><tr><th>Nombre</th><th>Usuario</th><th>Rol</th><th>Área</th><th>Estado</th><th>Último acceso</th><th></th></tr></thead>
      <tbody><tr v-for="u in usuarios" :key="u.id">
        <td>{{ u.nombreCompleto }}<div class="small text-muted">CI {{ u.ci }}</div></td><td>{{ u.username }}</td><td>{{ u.rol }}</td><td>{{ u.areaAsignada }}</td>
        <td><span class="badge" :class="u.estado === 'ACTIVO' ? 'text-bg-success' : 'text-bg-secondary'">{{ u.estado }}</span>
          <span v-if="u.bloqueadoHasta && new Date(u.bloqueadoHasta) > new Date()" class="badge text-bg-danger ms-1">bloqueado</span></td>
        <td class="small">{{ fechaHora(u.ultimoAcceso) }}</td>
        <td class="text-nowrap">
          <button class="btn btn-sm btn-outline-primary me-1" title="Editar" @click="editar(u)"><i class="bi bi-pencil"></i></button>
          <button class="btn btn-sm btn-outline-secondary me-1" title="Restablecer contraseña" @click="reset(u)"><i class="bi bi-key"></i></button>
          <button v-if="u.estado === 'ACTIVO'" class="btn btn-sm btn-outline-danger" title="Desactivar" @click="estado(u, 'INACTIVO')"><i class="bi bi-person-x"></i></button>
          <button v-else class="btn btn-sm btn-outline-success" title="Activar" @click="estado(u, 'ACTIVO')"><i class="bi bi-person-check"></i></button>
        </td></tr></tbody>
    </table></div></div>
  </template>

  <template v-else>
    <div class="row g-3">
      <div class="col-md-3"><div class="list-group">
        <button v-for="r in roles" :key="r.id" class="list-group-item list-group-item-action" :class="{ active: rolSel?.id === r.id }" @click="elegirRol(r)">
          {{ r.nombre }}<div class="small opacity-75">{{ r.codigo }} · {{ r.permisos.length }} permisos</div></button></div></div>
      <div class="col-md-9">
        <div v-if="!rolSel" class="text-muted">Seleccione un rol.</div>
        <div v-else class="card"><div class="card-body">
          <div v-if="rolSel.codigo === 'ADMIN'" class="alert alert-warning py-2">El rol ADMIN tiene acceso total y no se puede modificar.</div>
          <h6>Menús visibles</h6>
          <div class="d-flex flex-wrap gap-3 mb-3">
            <div v-for="m in cat.menus" :key="m.codigo" class="form-check">
              <input :id="'m' + m.codigo" type="checkbox" class="form-check-input" :checked="menuSel.has(m.codigo)" :disabled="rolSel.codigo === 'ADMIN'" @change="alternar(menuSel, m.codigo)" />
              <label :for="'m' + m.codigo" class="form-check-label">{{ m.etiqueta }}</label></div></div>
          <h6>Permisos</h6>
          <div v-for="(lista, modulo) in permisosPorModulo" :key="modulo" class="mb-2">
            <div class="small text-muted fw-semibold">{{ modulo }}</div>
            <div class="form-check" v-for="p in lista" :key="p.codigo">
              <input :id="'p' + p.codigo" type="checkbox" class="form-check-input" :checked="permSel.has(p.codigo)" :disabled="rolSel.codigo === 'ADMIN'" @change="alternar(permSel, p.codigo)" />
              <label :for="'p' + p.codigo" class="form-check-label">{{ p.descripcion }} <code class="small">{{ p.codigo }}</code></label></div></div>
          <button v-if="rolSel.codigo !== 'ADMIN'" class="btn btn-primary mt-2" @click="guardarRol"><i class="bi bi-save"></i> Guardar accesos</button>
        </div></div>
      </div>
    </div>
  </template>

  <!-- modal usuario -->
  <div v-if="form" class="modal d-block" style="background:rgba(0,0,0,.4)"><div class="modal-dialog modal-lg"><div class="modal-content">
    <div class="modal-header"><h6 class="modal-title">{{ editId ? 'Editar usuario' : 'Nuevo usuario' }}</h6></div>
    <div class="modal-body row g-2">
      <div class="col-md-4"><label class="form-label">CI *</label><input v-model="form.ci" class="form-control" /></div>
      <div class="col-md-8"><label class="form-label">Nombres *</label><input v-model="form.nombres" class="form-control" /></div>
      <div class="col-md-6"><label class="form-label">Apellido paterno *</label><input v-model="form.apellidoPaterno" class="form-control" /></div>
      <div class="col-md-6"><label class="form-label">Apellido materno</label><input v-model="form.apellidoMaterno" class="form-control" /></div>
      <div class="col-md-6"><label class="form-label">Email</label><input v-model="form.email" type="email" class="form-control" /></div>
      <div class="col-md-6"><label class="form-label">Teléfono</label><input v-model="form.telefono" class="form-control" /></div>
      <div class="col-md-6"><label class="form-label">Rol *</label><select v-model="form.rolId" class="form-select"><option :value="null"></option>
        <option v-for="r in roles.filter((x) => x.estado === 'ACTIVO')" :key="r.id" :value="r.id">{{ r.nombre }}</option></select></div>
      <div class="col-md-6"><label class="form-label">Área asignada *</label><input v-model="form.areaAsignada" class="form-control" /></div>
      <template v-if="!editId">
        <div class="col-md-6"><label class="form-label">Usuario *</label><input v-model="form.username" class="form-control" autocomplete="off" /></div>
        <div class="col-md-6"><label class="form-label">Contraseña inicial * (mín. 8)</label><input v-model="form.password" type="text" class="form-control" autocomplete="off" />
          <div class="form-text">Deberá cambiarla en su primer ingreso.</div></div>
      </template>
    </div>
    <div class="modal-footer"><button class="btn btn-light" @click="form = null">Cancelar</button><button class="btn btn-primary" @click="guardar">Guardar</button></div>
  </div></div></div>
</template>
