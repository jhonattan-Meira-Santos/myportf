<script setup lang="ts">
import type { Pagina, Resumo } from '@/lib/tipos'
import { Bath, BedDouble, Car, ImageOff } from '@lucide/vue'
import { computed, inject, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import CampoMoeda from '@/components/CampoMoeda.vue'
import Paginacao from '@/components/Paginacao.vue'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Label } from '@/components/ui/label'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { Skeleton } from '@/components/ui/skeleton'
import { api, mensagemDe } from '@/lib/api'
import { plural, preco, rotuloEncerrado } from '@/lib/formato'
import { chaveVitrine } from './vitrine'

const vitrine = inject(chaveVitrine)!
const route = useRoute()
const router = useRouter()
const pagina = ref<Pagina<Resumo> | null>(null)
const erro = ref('')
let pedido = 0

const FILTROS = ['finalidade', 'tipo', 'cidade', 'quartos', 'minimo', 'maximo'] as const
type Filtro = typeof FILTROS[number]
const valor = (nome: Filtro) => String(route.query[nome] ?? '')
const filtrando = computed(() => FILTROS.some(f => valor(f)))

/** Os filtros ficam no endereço: dá para voltar, recarregar e compartilhar a busca. */
function filtrar(nome: Filtro, novo: unknown) {
  void router.replace({ query: { ...route.query, [nome]: novo ? String(novo) : undefined, pagina: undefined } })
}

function mudarPagina(numero: number) {
  void router.push({ query: { ...route.query, pagina: numero || undefined } })
}

watch(() => route.query, async (query) => {
  if (route.path !== '/')
    return
  const este = ++pedido
  erro.value = ''
  try {
    const resposta = await api.get<Pagina<Resumo>>(`/api/vitrine/imoveis?${new URLSearchParams(query as Record<string, string>)}`)
    if (este === pedido)
      pagina.value = resposta
  }
  catch (e) {
    erro.value = mensagemDe(e)
  }
}, { immediate: true })

document.title = vitrine.value!.nome
</script>

<template>
  <main class="mx-auto max-w-6xl px-4 py-8">
    <h1 class="text-3xl font-semibold tracking-tight text-balance">
      Imóveis de {{ vitrine!.nome }}
    </h1>
    <p v-if="vitrine!.bio" class="text-muted-foreground mt-2 max-w-2xl whitespace-pre-line">
      {{ vitrine!.bio }}
    </p>

    <section class="bg-muted/50 my-6 grid grid-cols-2 gap-3 rounded-xl p-4 sm:grid-cols-3 lg:grid-cols-6" aria-label="Filtros">
      <div class="space-y-1.5">
        <Label for="f-finalidade">Finalidade</Label>
        <NativeSelect id="f-finalidade" class="bg-background w-full rounded-lg" :model-value="valor('finalidade')" @update:model-value="filtrar('finalidade', $event)">
          <NativeSelectOption value="">
            Todas
          </NativeSelectOption>
          <NativeSelectOption value="VENDA">
            Comprar
          </NativeSelectOption>
          <NativeSelectOption value="ALUGUEL">
            Alugar
          </NativeSelectOption>
        </NativeSelect>
      </div>
      <div class="space-y-1.5">
        <Label for="f-tipo">Tipo</Label>
        <NativeSelect id="f-tipo" class="bg-background w-full rounded-lg" :model-value="valor('tipo')" @update:model-value="filtrar('tipo', $event)">
          <NativeSelectOption value="">
            Todos
          </NativeSelectOption>
          <NativeSelectOption v-for="t in vitrine!.tipos" :key="t.valor" :value="t.valor">
            {{ t.rotulo }}
          </NativeSelectOption>
        </NativeSelect>
      </div>
      <div class="space-y-1.5">
        <Label for="f-cidade">Cidade</Label>
        <NativeSelect id="f-cidade" class="bg-background w-full rounded-lg" :model-value="valor('cidade')" @update:model-value="filtrar('cidade', $event)">
          <NativeSelectOption value="">
            Todas
          </NativeSelectOption>
          <NativeSelectOption v-for="c in vitrine!.cidades" :key="c" :value="c">
            {{ c }}
          </NativeSelectOption>
        </NativeSelect>
      </div>
      <div class="space-y-1.5">
        <Label for="f-quartos">Quartos</Label>
        <NativeSelect id="f-quartos" class="bg-background w-full rounded-lg" :model-value="valor('quartos')" @update:model-value="filtrar('quartos', $event)">
          <NativeSelectOption value="">
            Qualquer
          </NativeSelectOption>
          <NativeSelectOption v-for="n in 5" :key="n" :value="String(n)">
            {{ n }} ou mais
          </NativeSelectOption>
        </NativeSelect>
      </div>
      <div class="space-y-1.5">
        <Label for="f-minimo">Valor mínimo</Label>
        <CampoMoeda id="f-minimo" class="bg-background" :model-value="valor('minimo') ? Number(valor('minimo')) : null" @update:model-value="filtrar('minimo', $event)" />
      </div>
      <div class="space-y-1.5">
        <Label for="f-maximo">Valor máximo</Label>
        <CampoMoeda id="f-maximo" class="bg-background" :model-value="valor('maximo') ? Number(valor('maximo')) : null" @update:model-value="filtrar('maximo', $event)" />
      </div>
    </section>

    <p v-if="erro" role="alert" class="text-destructive text-sm">
      {{ erro }}
    </p>
    <div v-else-if="!pagina" class="grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
      <Skeleton v-for="i in 6" :key="i" class="h-72" />
    </div>
    <div v-else-if="!pagina.itens.length" class="text-muted-foreground rounded-xl border border-dashed p-12 text-center text-sm">
      <p>{{ filtrando ? 'Nenhum imóvel com esses filtros.' : 'Ainda não há imóveis publicados.' }}</p>
      <Button v-if="filtrando" variant="outline" class="mt-4" @click="router.replace({ query: {} })">
        Limpar filtros
      </Button>
    </div>
    <template v-else>
      <p class="text-muted-foreground mb-3 text-sm" aria-live="polite">
        {{ pagina.total === 1 ? '1 imóvel' : `${pagina.total} imóveis` }}
      </p>
      <ul class="grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
        <li v-for="i in pagina.itens" :key="i.id">
          <RouterLink :to="`/imovel/${i.id}`" class="group focus-visible:ring-ring/50 bg-card block h-full overflow-hidden rounded-xl border transition-shadow outline-none hover:shadow-md focus-visible:ring-3">
            <div class="bg-muted relative aspect-4/3 overflow-hidden">
              <img v-if="i.capa" :src="i.capa" alt="" class="size-full object-cover transition-transform duration-300 group-hover:scale-[1.03]" :class="{ 'opacity-60 grayscale': !i.disponivel }" loading="lazy">
              <ImageOff v-else class="text-muted-foreground absolute inset-0 m-auto size-8" />
              <Badge class="absolute top-3 left-3" :variant="i.disponivel ? 'default' : 'secondary'">
                {{ i.disponivel ? (i.finalidade === 'VENDA' ? 'Venda' : 'Aluguel') : rotuloEncerrado(i.finalidade) }}
              </Badge>
            </div>
            <div class="p-4">
              <p class="text-lg font-semibold">
                {{ preco(i) }}
              </p>
              <h2 class="mt-0.5 line-clamp-2 font-medium">
                {{ i.titulo }}
              </h2>
              <p class="text-muted-foreground mt-1 text-sm">
                {{ i.tipoRotulo }} · {{ i.bairro }}, {{ i.cidade }}/{{ i.uf }}
              </p>
              <ul class="text-muted-foreground mt-3 flex flex-wrap gap-4 text-sm">
                <li v-if="i.quartos" class="flex items-center gap-1.5">
                  <BedDouble class="size-4" /> {{ plural(i.quartos, 'quarto') }}
                </li>
                <li v-if="i.banheiros" class="flex items-center gap-1.5">
                  <Bath class="size-4" /> {{ plural(i.banheiros, 'banheiro') }}
                </li>
                <li v-if="i.vagas" class="flex items-center gap-1.5">
                  <Car class="size-4" /> {{ plural(i.vagas, 'vaga') }}
                </li>
              </ul>
            </div>
          </RouterLink>
        </li>
      </ul>
      <Paginacao :pagina="pagina.pagina" :total-paginas="pagina.totalPaginas" @mudar="mudarPagina" />
    </template>
  </main>
</template>
