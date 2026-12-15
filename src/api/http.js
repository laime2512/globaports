import axios from 'axios'

const http = axios.create({ baseURL: (import.meta.env.VITE_API_URL || '') + '/api', timeout: 20000 })

http.interceptors.request.use((cfg) => {
  const t = localStorage.getItem('gp_token')
  if (t) cfg.headers.Authorization = `Bearer ${t}`
  return cfg
})

http.interceptors.response.use(
  (r) => r,
  (err) => {
    if (err.response?.status === 401 && !err.config.url.includes('/auth/login')) {
      localStorage.removeItem('gp_token')
      localStorage.removeItem('gp_sesion')
      if (location.pathname !== '/login') location.href = '/login'
    }
    return Promise.reject(err)
  }
)

/** Mensaje legible a partir de un error RFC 7807 / validación del backend. */
export function mensajeError(err) {
  const d = err?.response?.data
  if (d) {
    if (d.errores && typeof d.errores === 'object') {
      const det = Object.entries(d.errores).map(([k, v]) => `${k}: ${v}`).join(' · ')
      return `${d.detail || 'Datos inválidos'} (${det})`
    }
    if (d.detail) return d.detail
    if (d.message) return d.message
  }
  if (err?.code === 'ECONNABORTED') return 'El servidor tardó demasiado en responder'
  if (!err?.response) return 'No se pudo conectar con el servidor'
  return `Error ${err.response.status}`
}

export default http
