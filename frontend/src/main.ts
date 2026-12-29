import { createPinia } from 'pinia'
import { createApp } from 'vue'
import App from './App.vue'
import { definirAoPerderSessao } from './lib/api'
import FalhaInicial from './pages/FalhaInicial.vue'
import { criarRouter } from './router'
import { useContexto } from './stores/contexto'
import { useSessao } from './stores/sessao'
import './style.css'

async function iniciar() {
  const pinia = createPinia()
  const contexto = useContexto(pinia)
  const sessao = useSessao(pinia)
  try {
    await contexto.carregar()
    if (contexto.tipo === 'PAINEL')
      await sessao.carregar()
  }
  catch {
    createApp(FalhaInicial).mount('#app')
    return
  }
  const router = criarRouter(contexto.tipo)
  definirAoPerderSessao(() => {
    sessao.$reset()
    void router.push({ path: '/entrar', query: { voltar: router.currentRoute.value.fullPath } })
  })
  createApp(App).use(pinia).use(router).mount('#app')
}

void iniciar()
