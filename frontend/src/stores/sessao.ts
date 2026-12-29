import { defineStore } from 'pinia'
import { api } from '@/lib/api'

interface Sessao {
  nome: string | null
  papel: 'ADMIN' | 'CORRETOR' | null
}

export const useSessao = defineStore('sessao', {
  state: (): Sessao => ({ nome: null, papel: null }),
  getters: {
    inicio: state => (state.papel === 'ADMIN' ? '/admin/corretores' : '/painel/anuncios'),
  },
  actions: {
    async carregar() {
      this.$patch(await api.get<Sessao>('/api/auth/sessao'))
    },
    async entrar(email: string, senha: string) {
      this.$patch(await api.post<Sessao>('/api/auth/login', { email, senha }))
    },
    async sair() {
      await api.post('/api/auth/logout')
      this.$reset()
    },
  },
})
