<script setup>
import { ref } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useAuth } from '../stores/auth'
import { mensajeError } from '../api/http'

const auth = useAuth(), router = useRouter(), route = useRoute()
const username = ref(''), password = ref(''), error = ref(''), cargando = ref(false)

async function entrar() {
  error.value = ''; cargando.value = true
  try {
    await auth.login(username.value.trim(), password.value)
    router.replace(route.query.volver || '/')
  } catch (e) { error.value = mensajeError(e) } finally { cargando.value = false }
}
</script>

<template>
  <div class="login-fondo d-flex flex-column align-items-center justify-content-center">
    <img src="/logo.png" alt="Globaports" style="width:340px;max-width:90vw" class="mb-3" />
    <form class="card shadow-sm p-4" style="width:360px" @submit.prevent="entrar">
      <h5 class="mb-1">Ingreso al sistema</h5>
      <p class="text-muted small">Use su usuario y contraseña</p>
      <div v-if="error" class="alert alert-danger py-2">{{ error }}</div>
      <label class="form-label">Usuario</label>
      <input v-model="username" class="form-control mb-3" autocomplete="username" autofocus required />
      <label class="form-label">Contraseña</label>
      <input v-model="password" type="password" class="form-control mb-3" autocomplete="current-password" required />
      <button class="btn btn-primary w-100" :disabled="cargando">{{ cargando ? 'Ingresando…' : 'Ingresar' }}</button>
    </form>
  </div>
</template>
