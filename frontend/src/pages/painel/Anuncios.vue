<script setup lang="ts">
import type { ItemPainel, Pagina } from '@/lib/tipos'
import { ImageOff, Plus, Search } from '@lucide/vue'
import { watchDebounced } from '@vueuse/core'
import { ref } from 'vue'
import { toast } from 'vue-sonner'
import Cabecalho from '@/components/Cabecalho.vue'
import Paginacao from '@/components/Paginacao.vue'
import SituacaoCanal from '@/components/SituacaoCanal.vue'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Skeleton } from '@/components/ui/skeleton'
import { api, mensagemDe } from '@/lib/api'
import { preco, rotuloEncerrado } from '@/lib/formato'

const busca = ref('')
const pagina = ref<Pagina<ItemPainel> | null>(null)
let pedido = 0

async function carregar(numero = 0) {
  const este = ++pedido
  try {
    const resposta = await api.get<Pagina<ItemPainel>>(`/api/painel/anuncios?${new URLSearchParams({ busca: busca.value, pagina: String(numero) })}`)
    if (este === pedido)
      pagina.value = resposta
  }
  catch (e) {
    toast.error(mensagemDe(e))
  }
}

void carregar()
watchDebounced(busca, () => carregar(), { debounce: 300 })
</script>

<template>
  <Cabecalho titulo="Anúncios">
    <Button as-child>
      <RouterLink to="/painel/anuncios/novo">
        <Plus /> Novo anúncio
      </RouterLink>
    </Button>
  </Cabecalho>

  <div class="relative mb-4 max-w-sm">
    <Search class="text-muted-foreground absolute top-2 left-2.5 size-4" />
    <Input v-model="busca" class="bg-background pl-8" type="search" placeholder="Título, bairro ou cidade" aria-label="Buscar anúncios" />
  </div>

  <div v-if="!pagina" class="space-y-3">
    <Skeleton v-for="i in 3" :key="i" class="h-24" />
  </div>
  <p v-else-if="!pagina.itens.length" class="text-muted-foreground rounded-xl border border-dashed p-10 text-center text-sm">
    {{ busca ? 'Nenhum anúncio encontrado.' : 'Você ainda não tem anúncios. Crie o primeiro.' }}
  </p>
  <ul v-else class="space-y-3">
    <li v-for="{ anuncio: a, publicacoes } in pagina.itens" :key="a.id">
      <RouterLink :to="`/painel/anuncios/${a.id}`" class="bg-card hover:border-primary/40 focus-visible:ring-ring/50 flex gap-4 overflow-hidden rounded-xl border p-3 transition-colors outline-none focus-visible:ring-3">
        <img v-if="a.capa" :src="a.capa" alt="" class="size-20 shrink-0 rounded-lg object-cover sm:h-24 sm:w-32" loading="lazy">
        <span v-else class="bg-muted text-muted-foreground flex size-20 shrink-0 items-center justify-center rounded-lg sm:h-24 sm:w-32"><ImageOff class="size-5" /></span>
        <div class="min-w-0 flex-1">
          <h2 class="truncate font-medium">
            {{ a.titulo }}
          </h2>
          <p class="text-muted-foreground truncate text-sm">
            {{ a.tipoRotulo }} · {{ a.bairro }}, {{ a.cidade }}/{{ a.uf }}
          </p>
          <p class="mt-0.5 text-sm font-medium">
            {{ preco(a) }}
          </p>
          <div class="mt-2 flex flex-wrap gap-1.5">
            <Badge :variant="a.status === 'PUBLICADO' ? 'default' : 'outline'">
              {{ a.status === 'PUBLICADO' ? 'Publicado' : 'Rascunho' }}
            </Badge>
            <Badge v-if="!a.disponivel" variant="secondary">
              {{ rotuloEncerrado(a.finalidade) }}
            </Badge>
            <SituacaoCanal v-for="p in publicacoes.filter(x => x.situacao !== 'DESVINCULADO')" :key="p.id" :publicacao="p" />
          </div>
        </div>
      </RouterLink>
    </li>
  </ul>
  <Paginacao v-if="pagina" :pagina="pagina.pagina" :total-paginas="pagina.totalPaginas" @mudar="carregar" />
</template>
