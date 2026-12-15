<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { mensajeError } from '../api/http'
import ClienteSelector from '../components/ClienteSelector.vue'
import { linea, total as calcTotal, requiereAlto, requiereAncho, tarifaBarniz, tarifaInstalacion } from '../utils/pricing'
import { bs, metrosACm } from '../utils/format'

const router = useRouter(), route = useRoute()
const catalogo = ref([])
const cliente = ref(null)
const zona = ref('URBANO'), conFactura = ref(false), comision = ref(0), redondeo = ref(false)
const direccion = ref(''), obs = ref('')
const error = ref(''), guardando = ref(false)

const nuevaFila = () => ({ cat: '', codigo: '', ancho: '', alto: '', cant: 1, soloHoja: false, barniz: false, instal: false })
const filas = ref(Array.from({ length: 6 }, nuevaFila))

onMounted(async () => {
  try { catalogo.value = (await http.get('/catalogo')).data } catch (e) { error.value = mensajeError(e) }
  // Llegamos desde el botón "Cotizar" de Clientes (?cliente=ID): el cliente ya queda elegido
  const idCliente = route.query.cliente
  if (idCliente) {
    try {
      cliente.value = (await http.get('/clientes/' + idCliente)).data
      if (cliente.value.direccionObra && !direccion.value) direccion.value = cliente.value.direccionObra
    } catch (e) { error.value = mensajeError(e) }
  }
})

const categorias = computed(() => [...new Set(catalogo.value.map((i) => i.categoriaCodigo))])
const itemsDe = (cat) => catalogo.value.filter((i) => i.categoriaCodigo === cat)
const itemDe = (f) => catalogo.value.find((i) => i.codigoItem === f.codigo)

function cambiarCategoria(f) { f.codigo = ''; f.soloHoja = f.barniz = f.instal = false }
function cambiarItem(f) {
  const it = itemDe(f)
  if (!it) return
  if (!(Number(it.tarifaSoloHoja) > 0)) f.soloHoja = false
  if (!(tarifaBarniz(it, zona.value) > 0)) f.barniz = false
  if (!(tarifaInstalacion(it, zona.value) > 0)) f.instal = false
}
function cambiarZona() { filas.value.forEach(cambiarItem) }

const calculadas = computed(() => filas.value.map((f) => {
  const it = itemDe(f)
  return { it, ...linea(it, { conFactura: conFactura.value, soloHoja: f.soloHoja, barniz: f.barniz, instal: f.instal,
    zona: zona.value, altoM: f.alto, anchoM: f.ancho, cant: f.cant }) }
}))
const subtotal = computed(() => calculadas.value.reduce((s, l) => s + l.subtotal, 0))
const total = computed(() => calcTotal(subtotal.value, comision.value, redondeo.value))
const filasUsadas = computed(() => filas.value.filter((f) => f.codigo))

function validar() {
  if (!cliente.value) return 'Seleccione un cliente'
  if (!filasUsadas.value.length) return 'Agregue al menos un ítem'
  for (const [i, f] of filas.value.entries()) {
    if (!f.codigo) continue
    const it = itemDe(f)
    if (requiereAlto(it.categoriaCodigo) && !(Number(f.alto) > 0)) return `Fila ${i + 1}: falta el alto`
    if (requiereAncho(it.categoriaCodigo) && !(Number(f.ancho) > 0)) return `Fila ${i + 1}: falta el ancho`
    if (!(Number(f.cant) >= 1)) return `Fila ${i + 1}: la cantidad debe ser 1 o más`
  }
  return ''
}

async function guardar() {
  error.value = validar()
  if (error.value) return
  guardando.value = true
  try {
    const body = {
      tipoDocumento: 'COTIZACION', clienteId: cliente.value.id, direccionEntrega: direccion.value || undefined,
      conFactura: conFactura.value, zona: zona.value, comision: Number(comision.value) || 0, redondeo: redondeo.value,
      observacionesGenerales: obs.value || undefined,
      items: filasUsadas.value.map((f) => ({
        codigoItem: f.codigo, altoCm: metrosACm(f.alto) ?? 0, anchoCm: metrosACm(f.ancho) ?? 0, cantidad: Number(f.cant),
        soloHoja: f.soloHoja, incluyeBarnizado: f.barniz, incluyeInstalacion: f.instal
      }))
    }
    const { data } = await http.post('/pedidos', body)
    router.push('/pedidos/' + data.idPedido)
  } catch (e) { error.value = mensajeError(e) } finally { guardando.value = false }
}
</script>

<template>
  <h4 class="mb-3">Cotizador</h4>
  <div v-if="error" class="alert alert-danger">{{ error }}</div>

  <div class="card mb-3"><div class="card-body">
    <label class="form-label fw-semibold">Cliente</label>
    <ClienteSelector v-model="cliente" />
    <div class="row g-2 mt-1">
      <div class="col-md-6"><input v-model="direccion" class="form-control" placeholder="Dirección de entrega (opcional)" /></div>
      <div class="col-md-6"><input v-model="obs" class="form-control" placeholder="Observaciones (opcional)" /></div>
    </div>
  </div></div>

  <div class="card mb-3"><div class="table-responsive">
    <table class="table table-sm grid-cot m-0">
      <thead class="table-light"><tr>
        <th>#</th><th>Tipo</th><th style="min-width:230px">Ítem</th><th>Ancho m</th><th>Alto m</th><th>Cant.</th>
        <th class="num">Precio x m²/ml</th><th class="num">Medida</th><th title="Solo hoja">Sol.H</th><th>Barniz</th><th>Inst.</th><th class="num">Precio Bs.</th><th></th>
      </tr></thead>
      <tbody>
        <tr v-for="(f, i) in filas" :key="i">
          <td>{{ i + 1 }}</td>
          <td><select v-model="f.cat" class="form-select form-select-sm" @change="cambiarCategoria(f)"><option value=""></option>
            <option v-for="c in categorias" :key="c">{{ c }}</option></select></td>
          <td><select v-model="f.codigo" class="form-select form-select-sm" :disabled="!f.cat" @change="cambiarItem(f)"><option value=""></option>
            <option v-for="it in itemsDe(f.cat)" :key="it.codigoItem" :value="it.codigoItem">{{ it.especificacion }}</option></select></td>
          <td><input v-model="f.ancho" type="number" step="0.01" min="0" class="form-control form-control-sm"
                :disabled="!calculadas[i].it || !requiereAncho(calculadas[i].it.categoriaCodigo)" /></td>
          <td><input v-model="f.alto" type="number" step="0.01" min="0" class="form-control form-control-sm"
                :disabled="!calculadas[i].it || !requiereAlto(calculadas[i].it.categoriaCodigo)" /></td>
          <td><input v-model.number="f.cant" type="number" min="1" class="form-control form-control-sm" style="width:70px" :disabled="!f.codigo" /></td>
          <td class="num">{{ calculadas[i].it ? bs(calculadas[i].precioMedida) : '' }}</td>
          <td class="num">{{ calculadas[i].it ? calculadas[i].medida : '' }}</td>
          <td class="text-center"><input type="checkbox" class="form-check-input" v-model="f.soloHoja"
                :disabled="!calculadas[i].it || !(Number(calculadas[i].it.tarifaSoloHoja) > 0)" /></td>
          <td class="text-center"><input type="checkbox" class="form-check-input" v-model="f.barniz"
                :disabled="!calculadas[i].it || !(tarifaBarniz(calculadas[i].it, zona) > 0)" /></td>
          <td class="text-center"><input type="checkbox" class="form-check-input" v-model="f.instal"
                :disabled="!calculadas[i].it || !(tarifaInstalacion(calculadas[i].it, zona) > 0)" /></td>
          <td class="num fw-semibold">{{ calculadas[i].it ? bs(calculadas[i].subtotal) : '' }}</td>
          <td><button class="btn btn-sm text-danger" title="Limpiar fila" @click="Object.assign(f, nuevaFila())"><i class="bi bi-x-lg"></i></button></td>
        </tr>
      </tbody>
    </table>
  </div>
  <div class="card-footer"><button class="btn btn-sm btn-outline-secondary" @click="filas.push(nuevaFila())"><i class="bi bi-plus"></i> Agregar fila</button></div></div>

  <div class="row g-3">
    <div class="col-md-6"><div class="card"><div class="card-body">
      <div class="row g-2 align-items-center">
        <div class="col-6"><label class="form-label m-0">Zona</label>
          <select v-model="zona" class="form-select" @change="cambiarZona"><option value="URBANO">Urbano</option><option value="RURAL">Rural</option></select></div>
        <div class="col-6"><label class="form-label m-0">Facturación</label>
          <select v-model="conFactura" class="form-select"><option :value="false">Sin factura</option><option :value="true">Con factura</option></select></div>
        <div class="col-6"><label class="form-label m-0">Comisión Bs.</label>
          <input v-model.number="comision" type="number" min="0" step="1" class="form-control" /></div>
        <div class="col-6 pt-4"><div class="form-check"><input id="red" v-model="redondeo" type="checkbox" class="form-check-input" />
          <label for="red" class="form-check-label">Redondear a la decena</label></div></div>
      </div>
    </div></div></div>
    <div class="col-md-6"><div class="card"><div class="card-body">
      <div class="d-flex justify-content-between"><span>Suma</span><span class="num">{{ bs(subtotal) }}</span></div>
      <div class="d-flex justify-content-between"><span>Comisión</span><span class="num">{{ bs(comision || 0) }}</span></div>
      <hr class="my-2" />
      <div class="d-flex justify-content-between fs-4 fw-bold"><span>Precio total Bs.</span><span class="num">{{ bs(total) }}</span></div>
      <button class="btn btn-primary w-100 mt-3" :disabled="guardando" @click="guardar"><i class="bi bi-save"></i> {{ guardando ? 'Guardando…' : 'Guardar cotización' }}</button>
    </div></div></div>
  </div>
</template>
