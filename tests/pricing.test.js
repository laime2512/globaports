import test from 'node:test'
import assert from 'node:assert/strict'
import { linea, total } from '../src/utils/pricing.js'

const cat = (cod, base, solo, bu, br, iu, ir) => ({ categoriaCodigo: cod, precioBase: base, precioConFactura: base * 1.13,
  tarifaSoloHoja: solo, tarifaBarnizUrbano: bu, tarifaBarnizRural: br, tarifaInstalUrbano: iu, tarifaInstalRural: ir })
const MARCO = (b) => cat('MARCO', b, 0, 100, 120, 80, 100)
const PLACA = cat('PLACA', 750, 300, 350, 350, 100, 130)
const MACIZA = cat('P_MACIZA', 1100, 300, 350, 350, 100, 130)
const VENTANA = cat('VENTANA', 675, 300, 0, 0, 0, 0)

// Ejemplo del Excel (zona Rural): 7585 -> +1 comisión = 7586 -> redondeado 7590
test('ejemplo del Excel COTIZADOR', () => {
  const z = 'RURAL', base = { conFactura: false, zona: z, soloHoja: false, barniz: false, instal: false }
  const ls = [
    linea(MARCO(180), { ...base, altoM: 1, anchoM: 1, cant: 1 }),
    linea(MARCO(110), { ...base, altoM: 2, anchoM: 1, cant: 1 }),
    linea(PLACA, { ...base, soloHoja: true, barniz: true, instal: true, altoM: 2, anchoM: 1, cant: 2 }),
    linea(MACIZA, { ...base, barniz: true, instal: true, altoM: 2, anchoM: 0.9, cant: 1 }),
    linea(VENTANA, { ...base, altoM: 1, anchoM: 1, cant: 1 })
  ]
  assert.deepEqual(ls.map((l) => l.subtotal), [540, 550, 3360, 2460, 675])
  const suma = ls.reduce((s, l) => s + l.subtotal, 0)
  assert.equal(suma, 7585)
  assert.equal(total(suma, 1, false), 7586)
  assert.equal(total(suma, 1, true), 7590)
})
test('zona urbana usa otras tarifas', () => {
  const l = linea(MACIZA, { conFactura: false, zona: 'URBANO', soloHoja: false, barniz: true, instal: true, altoM: 2, anchoM: 0.9, cant: 1 })
  assert.equal(l.subtotal, 2430)
})
