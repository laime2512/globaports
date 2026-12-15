import { ref, onMounted } from 'vue'
import http, { mensajeError } from '../api/http'

export function usePedido(id) {
  const p = ref(null), error = ref('')
  const cargar = async () => {
    try { p.value = (await http.get('/pedidos/' + id)).data } catch (e) { error.value = mensajeError(e) }
  }
  onMounted(cargar)
  return { p, error, cargar }
}
