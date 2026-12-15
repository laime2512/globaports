import { defineStore } from 'pinia'
import http from '../api/http'

export const useAuth = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('gp_token'),
    sesion: JSON.parse(localStorage.getItem('gp_sesion') || 'null')
  }),
  getters: {
    autenticado: (s) => !!s.token && !!s.sesion,
    usuario: (s) => s.sesion?.usuario,
    menus: (s) => (s.sesion?.menus || []).slice().sort((a, b) => a.orden - b.orden),
    permisos: (s) => s.sesion?.permisos || []
  },
  actions: {
    tiene(p) { return this.permisos.includes(p) },
    async login(username, password) {
      const { data } = await http.post('/auth/login', { username, password })
      this.token = data.token
      this.sesion = data.sesion
      localStorage.setItem('gp_token', data.token)
      localStorage.setItem('gp_sesion', JSON.stringify(data.sesion))
    },
    logout() {
      this.token = null
      this.sesion = null
      localStorage.removeItem('gp_token')
      localStorage.removeItem('gp_sesion')
    }
  }
})
