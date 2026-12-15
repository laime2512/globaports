const nf = new Intl.NumberFormat('es-BO', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
export const bs = (v) => (v === null || v === undefined || v === '' ? '' : nf.format(Number(v)))
export const num = (v, d = 2) => (v === null || v === undefined ? '' : Number(v).toLocaleString('es-BO', { minimumFractionDigits: 0, maximumFractionDigits: d }))
export const fecha = (v) => (v ? new Date(v).toLocaleDateString('es-BO') : '')
export const fechaHora = (v) => (v ? new Date(v).toLocaleString('es-BO') : '')
export const fechaLarga = (d = new Date()) => d.toLocaleDateString('es-BO', { day: 'numeric', month: 'long', year: 'numeric' })
export const cmAMetros = (cm) => (cm === null || cm === undefined ? '' : Number(cm) / 100)
export const metrosACm = (m) => (m === '' || m === null || m === undefined ? null : Math.round(Number(m) * 10000) / 100)

export const ESTADOS = {
  COTIZACION: ['Cotización', 'secondary'], INGRESO: ['Ingreso', 'info'], EN_PRODUCCION: ['En producción', 'warning'],
  CONTROL_CALIDAD: ['Control de calidad', 'primary'], LISTO_ENTREGA: ['Listo para entrega', 'success'],
  ENTREGADO: ['Entregado', 'dark'], ANULADO: ['Anulado', 'danger']
}
export const estadoTxt = (e) => (ESTADOS[e] ? ESTADOS[e][0] : e)
export const estadoColor = (e) => (ESTADOS[e] ? ESTADOS[e][1] : 'secondary')
