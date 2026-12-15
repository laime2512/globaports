<script setup>
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useAuth } from '../stores/auth'

const auth = useAuth(), router = useRouter()
const menus = computed(() => auth.menus)
// La barra lateral se puede ocultar; la preferencia se recuerda en este navegador
let guardado = false
try { guardado = localStorage.getItem('gp_menu_oculto') === '1' } catch { /* sin almacenamiento */ }
const oculto = ref(guardado)
watch(oculto, (v) => { try { localStorage.setItem('gp_menu_oculto', v ? '1' : '0') } catch { /* ignorar */ } })
function salir() { auth.logout(); router.replace('/login') }
</script>

<template>
  <div class="d-flex">
    <aside class="sidebar p-3 d-flex flex-column no-print" :class="{ oculta: oculto }">
      <button class="btn btn-sm btn-outline-light mb-2 align-self-end" title="Ocultar menú" @click="oculto = true"><i class="bi bi-chevron-double-left"></i></button>
      <img src="/logo.png" alt="Globaports" class="marca" />
      <ul class="nav flex-column gap-1 flex-grow-1">
        <li v-for="m in menus" :key="m.id" class="nav-item">
          <router-link class="nav-link" :to="m.ruta"><i :class="['bi', m.icono, 'me-2']"></i>{{ m.etiqueta }}</router-link>
        </li>
      </ul>
      <div class="text-secondary small border-top border-secondary pt-2">
        <div class="text-white">{{ auth.usuario?.nombreCompleto }}</div>
        <div>{{ auth.usuario?.rol }}</div>
        <button class="btn btn-sm btn-outline-light mt-2 w-100" @click="salir"><i class="bi bi-box-arrow-left"></i> Salir</button>
      </div>
    </aside>
    <button v-if="oculto" class="btn btn-dark btn-menu no-print" title="Mostrar menú" @click="oculto = false"><i class="bi bi-list"></i></button>
    <main class="flex-grow-1 p-4" style="min-width:0" :class="{ 'pt-5': oculto }"><router-view /></main>
  </div>
</template>
