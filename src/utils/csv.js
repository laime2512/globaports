// Exporta filas a CSV (separador ";" y BOM UTF-8 para que Excel en español lo abra bien).
export function exportarCsv(nombre, columnas, filas) {
  const esc = (v) => {
    const s = v === null || v === undefined ? '' : String(v)
    return /[";\n\r]/.test(s) ? '"' + s.replace(/"/g, '""') + '"' : s
  }
  const lineas = [columnas.map((c) => esc(c.titulo)).join(';')]
  for (const f of filas) lineas.push(columnas.map((c) => esc(typeof c.valor === 'function' ? c.valor(f) : f[c.valor])).join(';'))
  const blob = new Blob(['﻿' + lineas.join('\r\n')], { type: 'text/csv;charset=utf-8' })
  const a = document.createElement('a')
  a.href = URL.createObjectURL(blob)
  a.download = nombre
  a.click()
  URL.revokeObjectURL(a.href)
}

export const hoyISO = () => new Date().toISOString().slice(0, 10)
export const inicioMesISO = () => { const d = new Date(); return new Date(d.getFullYear(), d.getMonth(), 1).toLocaleDateString('sv') }
