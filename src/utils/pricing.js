// Modelo de precios del Excel "COTIZADOR" (réplica del backend PedidoCalculadora.java).
// Las medidas se digitan en METROS (como en el Excel); al backend se envían en centímetros.

export const CAT_LONGITUD = ['MARCO', 'CUBREJUNTA', 'ZOCALO']

export const requiereAlto = (cat) => cat !== 'ZOCALO'
export const requiereAncho = (cat) => cat !== 'CUBREJUNTA'

const r2 = (n) => Math.round((n + Number.EPSILON) * 100) / 100

/** Medida cobrable: ml para marco/cubrejunta/zócalo, m² para el resto. */
export function medida(cat, altoM, anchoM, cant) {
  const alto = Number(altoM) || 0
  const ancho = Number(anchoM) || 0
  const c = Number(cant) || 0
  if (cat === 'MARCO') return (alto * 2 + ancho) * c
  if (cat === 'CUBREJUNTA') return alto * c
  if (cat === 'ZOCALO') return ancho * c
  return alto * ancho * c
}

export function tarifaBarniz(item, zona) {
  return Number(zona === 'RURAL' ? item.tarifaBarnizRural : item.tarifaBarnizUrbano) || 0
}
export function tarifaInstalacion(item, zona) {
  return Number(zona === 'RURAL' ? item.tarifaInstalRural : item.tarifaInstalUrbano) || 0
}

/** Línea del cotizador. `item` = ítem del catálogo (con tarifas de su categoría). */
export function linea(item, { conFactura, soloHoja, barniz, instal, zona, altoM, anchoM, cant }) {
  if (!item) return { medida: 0, precioMedida: 0, descSoloHoja: 0, barnizado: 0, instalacion: 0, subtotal: 0 }
  const cat = item.categoriaCodigo
  const m = medida(cat, altoM, anchoM, cant)
  const precioMedida = Number(conFactura ? item.precioConFactura : item.precioBase)
  const c = Number(cant) || 0
  const descSoloHoja = soloHoja ? (Number(item.tarifaSoloHoja) || 0) * c : 0
  const barnizado = barniz ? tarifaBarniz(item, zona) * c : 0
  const instalacion = instal ? tarifaInstalacion(item, zona) * c : 0
  const subtotal = r2(precioMedida * m) - descSoloHoja + barnizado + instalacion
  return { medida: r2(m), precioMedida, descSoloHoja, barnizado, instalacion, subtotal: r2(subtotal) }
}

/** ROUND(x,-1) de Excel (mitades hacia arriba). */
export const redondearDecena = (v) => Math.round(v / 10) * 10

export function total(subtotal, comision, redondeo, descuento = 0, envio = 0) {
  let base = (Number(subtotal) || 0) + (Number(comision) || 0)
  if (redondeo) base = redondearDecena(base)
  return r2(base - (Number(descuento) || 0) + (Number(envio) || 0))
}
