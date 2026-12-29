import type { Contexto } from '@/lib/tipos'
import { defineStore } from 'pinia'
import { api } from '@/lib/api'

/** Diz se este endereço é o painel, a vitrine de um corretor ou o domínio principal. */
export const useContexto = defineStore('contexto', {
  state: (): Contexto => ({ tipo: 'RAIZ', slug: null, urlPainel: '', modeloUrlVitrine: '', maxFotos: 0 }),
  actions: {
    async carregar() {
      this.$patch(await api.get<Contexto>('/api/contexto'))
    },
  },
})
