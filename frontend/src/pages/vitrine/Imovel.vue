<script setup lang="ts">
import type { Imovel } from '@/lib/tipos'
import { ArrowLeft, Bath, BedDouble, Car, Check, ChevronLeft, ChevronRight, MapPin, MessageCircle } from '@lucide/vue'
import { onKeyStroke, useSwipe } from '@vueuse/core'
import { computed, inject, ref, useTemplateRef } from 'vue'
import { useRoute } from 'vue-router'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogTitle } from '@/components/ui/dialog'
import { Skeleton } from '@/components/ui/skeleton'
import { api, mensagemDe } from '@/lib/api'
import { linkWhatsapp, moeda, plural, preco, rotuloEncerrado } from '@/lib/formato'
import { chaveVitrine } from './vitrine'

const vitrine = inject(chaveVitrine)!
const route = useRoute()
const imovel = ref<Imovel | null>(null)
const erro = ref('')
const aberta = ref(false)
const atual = ref(0)
const visor = useTemplateRef<HTMLElement>('visor')

const r = computed(() => imovel.value!.resumo)
const endereco = computed(() => {
  const i = imovel.value!
  const rua = [i.logradouro, i.numero, i.complemento].filter(Boolean).join(', ')
  return `${rua} - ${r.value.bairro}, ${r.value.cidade}/${r.value.uf}${i.cep ? `, ${i.cep}` : ''}`
})
const contato = computed(() => vitrine.value?.whatsapp
  ? linkWhatsapp(vitrine.value.whatsapp, `Olá! Tenho interesse no imóvel "${r.value.titulo}": ${location.origin}/imovel/${r.value.id}`)
  : null)

async function carregar() {
  try {
    imovel.value = await api.get(`/api/vitrine/imoveis/${route.params.id}`)
    document.title = `${r.value.titulo} | ${vitrine.value!.nome}`
  }
  catch (e) {
    erro.value = mensagemDe(e)
  }
}
void carregar()

function abrir(indice: number) {
  atual.value = indice
  aberta.value = true
}

function passar(passo: number) {
  const total = imovel.value?.fotos.length ?? 0
  if (aberta.value && total)
    atual.value = (atual.value + passo + total) % total
}

onKeyStroke('ArrowRight', () => passar(1))
onKeyStroke('ArrowLeft', () => passar(-1))
useSwipe(visor, { onSwipeEnd: (_e, direcao) => direcao === 'left' ? passar(1) : direcao === 'right' && passar(-1) })
</script>

<template>
  <main class="mx-auto max-w-6xl px-4 py-6">
    <Button variant="ghost" as-child class="mb-4 -ml-2">
      <RouterLink to="/">
        <ArrowLeft /> Todos os imóveis
      </RouterLink>
    </Button>

    <h1 v-if="erro" class="py-16 text-center text-xl font-semibold">
      {{ erro }}
    </h1>
    <Skeleton v-else-if="!imovel" class="h-96" />
    <template v-else>
      <div class="grid gap-2 sm:grid-cols-4 sm:grid-rows-2">
        <button
          v-for="(foto, i) in imovel.fotos.slice(0, 5)" :key="foto.id" type="button"
          class="focus-visible:ring-ring/50 bg-muted relative overflow-hidden rounded-xl outline-none focus-visible:ring-3"
          :class="i === 0 ? (imovel.fotos.length > 1 ? 'aspect-4/3 sm:col-span-2 sm:row-span-2' : 'aspect-video sm:col-span-4 sm:row-span-2') : 'hidden aspect-4/3 sm:block'"
          :aria-label="`Ampliar foto ${i + 1} de ${imovel.fotos.length}`" @click="abrir(i)"
        >
          <img :src="i === 0 ? foto.url : foto.miniatura" alt="" class="size-full object-cover">
          <span v-if="imovel.fotos.length > 1 && (i === 4 || i === 0)" class="absolute right-3 bottom-3 rounded-full bg-black/70 px-3 py-1 text-xs font-medium text-white" :class="{ 'sm:hidden': i === 0 }">
            Ver {{ imovel.fotos.length }} fotos
          </span>
        </button>
      </div>

      <div class="mt-8 grid gap-10 lg:grid-cols-[1fr_20rem]">
        <article>
          <div class="flex flex-wrap gap-2">
            <Badge>{{ r.finalidade === 'VENDA' ? 'Venda' : 'Aluguel' }}</Badge>
            <Badge variant="secondary">
              {{ r.tipoRotulo }}
            </Badge>
            <Badge v-if="!r.disponivel" variant="destructive">
              {{ rotuloEncerrado(r.finalidade) }}
            </Badge>
          </div>
          <h1 class="mt-3 text-3xl font-semibold tracking-tight text-balance">
            {{ r.titulo }}
          </h1>
          <p class="text-muted-foreground mt-2 flex items-start gap-1.5">
            <MapPin class="mt-1 size-4 shrink-0" /> {{ endereco }}
          </p>
          <ul class="my-6 flex flex-wrap gap-x-8 gap-y-3 border-y py-4">
            <li class="flex items-center gap-2">
              <BedDouble class="text-primary size-5" /> {{ plural(r.quartos, 'quarto') }}
            </li>
            <li class="flex items-center gap-2">
              <Bath class="text-primary size-5" /> {{ plural(r.banheiros, 'banheiro') }}
            </li>
            <li class="flex items-center gap-2">
              <Car class="text-primary size-5" /> {{ plural(r.vagas, 'vaga') }}
            </li>
          </ul>
          <p class="leading-relaxed whitespace-pre-line">
            {{ imovel.descricao }}
          </p>

          <section v-if="imovel.condominio" class="mt-8">
            <h2 class="text-xl font-semibold">
              {{ imovel.condominio.nome }}
            </h2>
            <p v-if="imovel.condominio.descricao" class="text-muted-foreground mt-2 whitespace-pre-line">
              {{ imovel.condominio.descricao }}
            </p>
            <ul class="mt-4 grid grid-cols-2 gap-2 sm:grid-cols-3">
              <li v-for="c in imovel.condominio.comodidades" :key="c" class="flex items-center gap-2 text-sm">
                <Check class="text-primary size-4" /> {{ c }}
              </li>
            </ul>
          </section>
        </article>

        <aside class="bg-card h-fit rounded-xl border p-5 lg:sticky lg:top-24">
          <p class="text-2xl font-semibold">
            {{ preco(r) }}
          </p>
          <dl class="mt-3 space-y-1.5 text-sm">
            <div v-if="imovel.valorCondominio !== null" class="flex justify-between">
              <dt class="text-muted-foreground">
                Condomínio
              </dt>
              <dd>{{ moeda(imovel.valorCondominio) }}/mês</dd>
            </div>
            <div v-if="imovel.valorIptu !== null" class="flex justify-between">
              <dt class="text-muted-foreground">
                IPTU
              </dt>
              <dd>{{ moeda(imovel.valorIptu) }}/{{ imovel.iptuPeriodicidade === 'MENSAL' ? 'mês' : 'ano' }}</dd>
            </div>
          </dl>
          <Button v-if="contato" size="lg" class="mt-5 w-full" as-child>
            <a :href="contato" target="_blank" rel="noopener"><MessageCircle /> Falar com o corretor</a>
          </Button>
        </aside>
      </div>

      <Dialog v-model:open="aberta">
        <DialogContent class="max-w-none border-0 bg-black/95 p-2 text-white sm:max-w-[min(95vw,80rem)]">
          <DialogTitle class="sr-only">
            Fotos de {{ r.titulo }}
          </DialogTitle>
          <DialogDescription class="text-center text-sm text-white/80">
            {{ atual + 1 }} de {{ imovel.fotos.length }}
          </DialogDescription>
          <div ref="visor" class="relative flex items-center justify-center">
            <img :src="imovel.fotos[atual]!.url" :alt="`Foto ${atual + 1}`" class="max-h-[80vh] w-auto max-w-full rounded-lg object-contain">
            <template v-if="imovel.fotos.length > 1">
              <Button size="icon-lg" variant="secondary" class="absolute left-2" aria-label="Foto anterior" @click="passar(-1)">
                <ChevronLeft />
              </Button>
              <Button size="icon-lg" variant="secondary" class="absolute right-2" aria-label="Próxima foto" @click="passar(1)">
                <ChevronRight />
              </Button>
            </template>
          </div>
        </DialogContent>
      </Dialog>
    </template>
  </main>
</template>
