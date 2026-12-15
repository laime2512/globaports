import { createRouter, createWebHistory } from 'vue-router'
import { useAuth } from '../stores/auth'

const routes = [
  { path: '/login', name: 'login', component: () => import('../views/LoginView.vue'), meta: { publica: true } },
  // Vistas de impresión: sin menú lateral
  { path: '/pedidos/:id/cotizacion', name: 'cotizacion', component: () => import('../views/CotizacionPrint.vue'), meta: { permiso: 'PEDIDO_VER' } },
  { path: '/pedidos/:id/planilla-print', name: 'planilla-print', component: () => import('../views/PlanillaPrint.vue'), meta: { permiso: 'PEDIDO_VER' } },
  { path: '/pedidos/:id/reporte', name: 'reporte-cotizador', component: () => import('../views/ReporteCotizadorPrint.vue'), meta: { permiso: 'PEDIDO_VER' } },
  {
    path: '/', component: () => import('../views/LayoutView.vue'),
    children: [
      { path: '', redirect: '/dashboard' },
      { path: 'dashboard', name: 'dashboard', component: () => import('../views/DashboardView.vue') },
      { path: 'produccion', name: 'produccion', component: () => import('../views/ProduccionView.vue'), meta: { algun: ['PRODUCCION_GESTIONAR_ETAPAS', 'PEDIDO_VER_TODOS'] } },
      { path: 'pagos', name: 'pagos', component: () => import('../views/CajaView.vue'), meta: { algun: ['PAGO_REGISTRAR', 'REPORTE_VER'] } },
      { path: 'reportes', name: 'reportes', component: () => import('../views/ReportesView.vue'), meta: { permiso: 'REPORTE_VER' } },
      { path: 'auditoria', name: 'auditoria', component: () => import('../views/AuditoriaView.vue'), meta: { algun: ['REPORTE_VER', 'USUARIO_GESTIONAR'] } },
      { path: 'usuarios', name: 'usuarios', component: () => import('../views/UsuariosView.vue'), meta: { permiso: 'USUARIO_GESTIONAR' } },
      { path: 'pedidos', name: 'pedidos', component: () => import('../views/PedidosView.vue'), meta: { permiso: 'PEDIDO_VER' } },
      { path: 'pedidos/nuevo', name: 'pedido-nuevo', component: () => import('../views/CotizadorView.vue'), meta: { permiso: 'PEDIDO_CREAR' } },
      { path: 'pedidos/:id', name: 'pedido', component: () => import('../views/PedidoDetalleView.vue'), meta: { permiso: 'PEDIDO_VER' } },
      { path: 'pedidos/:id/planilla', name: 'planilla', component: () => import('../views/PlanillaView.vue'), meta: { permiso: 'PEDIDO_CREAR' } },
      { path: 'clientes', name: 'clientes', component: () => import('../views/ClientesView.vue') },
      { path: 'catalogo', name: 'catalogo', component: () => import('../views/CatalogoView.vue') },
      { path: ':pathMatch(.*)*', name: 'pendiente', component: () => import('../views/PendienteView.vue') }
    ]
  }
]

const router = createRouter({ history: createWebHistory(), routes })

router.beforeEach((to) => {
  const auth = useAuth()
  if (!to.meta.publica && !auth.autenticado) return { name: 'login', query: { volver: to.fullPath } }
  if (to.name === 'login' && auth.autenticado) return { path: '/' }
  if (to.meta.permiso === 'PEDIDO_VER' && !(auth.tiene('PEDIDO_VER_TODOS') || auth.tiene('PEDIDO_VER_PROPIOS'))) return { path: '/' }
  if (to.meta.permiso && to.meta.permiso !== 'PEDIDO_VER' && !auth.tiene(to.meta.permiso)) return { path: '/' }
  if (to.meta.algun && !to.meta.algun.some((p) => auth.tiene(p))) return { path: '/' }
})

export default router
