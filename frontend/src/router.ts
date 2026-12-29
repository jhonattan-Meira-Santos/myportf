import type { RouteRecordRaw } from 'vue-router'
import type { Contexto } from '@/lib/tipos'
import { createRouter, createWebHistory } from 'vue-router'
import { useSessao } from '@/stores/sessao'

const naoEncontrada: RouteRecordRaw = { path: '/:resto(.*)*', component: () => import('@/pages/NaoEncontrada.vue') }

const rotasPainel: RouteRecordRaw[] = [
  { path: '/', redirect: () => (useSessao().papel ? useSessao().inicio : '/entrar') },
  { path: '/entrar', component: () => import('@/pages/Entrar.vue'), meta: { titulo: 'Entrar' } },
  { path: '/convite/:token', component: () => import('@/pages/Convite.vue'), meta: { titulo: 'Definir senha' } },
  {
    path: '/admin',
    component: () => import('@/components/LayoutPainel.vue'),
    meta: { papel: 'ADMIN' },
    children: [
      { path: '', redirect: '/admin/corretores' },
      { path: 'corretores', component: () => import('@/pages/admin/Corretores.vue'), meta: { titulo: 'Corretores' } },
      { path: 'meta', component: () => import('@/pages/admin/Meta.vue'), meta: { titulo: 'App da Meta' } },
      { path: 'senha', component: () => import('@/pages/Senha.vue'), meta: { titulo: 'Senha' } },
    ],
  },
  {
    path: '/painel',
    component: () => import('@/components/LayoutPainel.vue'),
    meta: { papel: 'CORRETOR' },
    children: [
      { path: '', redirect: '/painel/anuncios' },
      { path: 'anuncios', component: () => import('@/pages/painel/Anuncios.vue'), meta: { titulo: 'Anúncios' } },
      { path: 'anuncios/novo', component: () => import('@/pages/painel/AnuncioEditar.vue'), meta: { titulo: 'Novo anúncio' } },
      { path: 'anuncios/:id(\\d+)', component: () => import('@/pages/painel/AnuncioEditar.vue'), meta: { titulo: 'Editar anúncio' } },
      { path: 'condominios', component: () => import('@/pages/painel/Condominios.vue'), meta: { titulo: 'Condomínios' } },
      { path: 'integracoes', component: () => import('@/pages/painel/Integracoes.vue'), meta: { titulo: 'Integrações' } },
      { path: 'perfil', component: () => import('@/pages/painel/Perfil.vue'), meta: { titulo: 'Perfil' } },
      { path: 'senha', component: () => import('@/pages/Senha.vue'), meta: { titulo: 'Senha' } },
    ],
  },
  naoEncontrada,
]

const rotasVitrine: RouteRecordRaw[] = [
  {
    path: '/',
    component: () => import('@/pages/vitrine/LayoutVitrine.vue'),
    children: [
      { path: '', component: () => import('@/pages/vitrine/Inicio.vue') },
      { path: 'imovel/:id(\\d+)', component: () => import('@/pages/vitrine/Imovel.vue') },
      naoEncontrada,
    ],
  },
]

const rotasRaiz: RouteRecordRaw[] = [{ path: '/', component: () => import('@/pages/Raiz.vue') }, naoEncontrada]

export function criarRouter(tipo: Contexto['tipo']) {
  const router = createRouter({
    history: createWebHistory(),
    routes: { PAINEL: rotasPainel, VITRINE: rotasVitrine, RAIZ: rotasRaiz }[tipo],
    scrollBehavior: (_para, _de, salva) => salva ?? { top: 0 },
  })

  if (tipo === 'PAINEL') {
    router.beforeEach((para) => {
      const sessao = useSessao()
      const papel = para.matched.find(r => r.meta.papel)?.meta.papel
      if (papel && !sessao.papel)
        return { path: '/entrar', query: { voltar: para.fullPath } }
      if ((papel && papel !== sessao.papel) || (para.path === '/entrar' && sessao.papel))
        return sessao.inicio
    })
    router.afterEach((para) => {
      document.title = para.meta.titulo ? `${para.meta.titulo} | MyPortf` : 'MyPortf'
    })
  }
  return router
}
