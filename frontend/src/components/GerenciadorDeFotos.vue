<script setup lang="ts">
import type { Foto } from '@/lib/tipos'
import { ArrowLeft, ArrowRight, ImagePlus, RotateCw, Trash2, X } from '@lucide/vue'
import { computed, ref, useTemplateRef } from 'vue'
import { toast } from 'vue-sonner'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Progress } from '@/components/ui/progress'
import { api, enviarArquivo, mensagemDe } from '@/lib/api'
import { criarFila } from '@/lib/filaDeFotos'
import { useContexto } from '@/stores/contexto'

const props = defineProps<{ anuncioId: number }>()
const fotos = defineModel<Foto[]>({ required: true })
const contexto = useContexto()
const base = `/api/painel/anuncios/${props.anuncioId}/fotos`
const seletor = useTemplateRef<HTMLInputElement>('seletor')
const arrastada = ref<number | null>(null)
const soltandoArquivos = ref(false)

const fila = criarFila(
  (arquivo, aoProgredir) => enviarArquivo<Foto>(base, arquivo, aoProgredir),
  async (prontas) => {
    const todas = [...fotos.value, ...prontas]
    // As fotos sobem em paralelo; regrava a ordem para respeitar a da escolha.
    if (prontas.length > 1)
      await gravarOrdem(todas, todas)
    else
      fotos.value = todas
  },
)

const naFila = computed(() => fila.itens.filter(i => i.situacao !== 'erro').length)
const vagas = computed(() => contexto.maxFotos - fotos.value.length - naFila.value)

function adicionar(lista: FileList | null | undefined) {
  const arquivos = [...(lista ?? [])]
  if (arquivos.length > vagas.value)
    toast.warning(`O limite é de ${contexto.maxFotos} fotos por anúncio. ${arquivos.length - Math.max(0, vagas.value)} não foram adicionadas.`)
  fila.adicionar(arquivos.slice(0, Math.max(0, vagas.value)))
  if (seletor.value)
    seletor.value.value = ''
}

function soltar(evento: DragEvent) {
  soltandoArquivos.value = false
  if (evento.dataTransfer?.files.length)
    adicionar(evento.dataTransfer.files)
}

async function mover(de: number, para: number) {
  if (de === para || para < 0 || para >= fotos.value.length)
    return
  const nova = [...fotos.value]
  nova.splice(para, 0, ...nova.splice(de, 1))
  await gravarOrdem(nova, fotos.value)
}

/** O modelo só reflete a atribuição no próximo render, por isso as listas vêm por parâmetro. */
async function gravarOrdem(nova: Foto[], seFalhar: Foto[]) {
  fotos.value = nova
  try {
    await api.put(`${base}/ordem`, nova.map(f => f.id))
  }
  catch (e) {
    fotos.value = seFalhar
    toast.error(mensagemDe(e))
  }
}

async function remover(foto: Foto) {
  try {
    await api.delete(`${base}/${foto.id}`)
    fotos.value = fotos.value.filter(f => f.id !== foto.id)
  }
  catch (e) {
    toast.error(mensagemDe(e))
  }
}

function soltarFoto(destino: number) {
  if (arrastada.value !== null)
    void mover(arrastada.value, destino)
  arrastada.value = null
}
</script>

<template>
  <div>
    <button
      type="button"
      class="hover:border-primary/60 hover:bg-primary/5 focus-visible:ring-ring/50 flex w-full flex-col items-center gap-1 rounded-xl border-2 border-dashed px-4 py-8 text-sm transition-colors outline-none focus-visible:ring-3 disabled:opacity-60"
      :class="{ 'border-primary bg-primary/5': soltandoArquivos }"
      :disabled="vagas <= 0"
      @click="seletor?.click()"
      @dragover.prevent="soltandoArquivos = arrastada === null"
      @dragleave="soltandoArquivos = false"
      @drop.prevent="soltar"
    >
      <ImagePlus class="text-primary size-7" />
      <span class="font-medium">Escolha ou arraste as fotos</span>
      <span class="text-muted-foreground">JPEG, PNG ou WebP. {{ fotos.length }} de {{ contexto.maxFotos }} usadas.</span>
    </button>
    <input ref="seletor" type="file" accept="image/jpeg,image/png,image/webp" multiple class="hidden" @change="adicionar(($event.target as HTMLInputElement).files)">

    <ul v-if="fila.itens.length" class="mt-4 space-y-2" aria-label="Envios">
      <li v-for="item in fila.itens" :key="item.chave" class="flex items-center gap-3 rounded-lg border px-3 py-2 text-sm">
        <span class="w-40 shrink-0 truncate">{{ item.arquivo.name }}</span>
        <template v-if="item.situacao === 'erro'">
          <span class="text-destructive flex-1" role="alert">{{ item.erro }}</span>
          <Button type="button" size="icon-sm" variant="ghost" aria-label="Tentar novamente" @click="fila.repetir(item)">
            <RotateCw />
          </Button>
          <Button type="button" size="icon-sm" variant="ghost" aria-label="Descartar" @click="fila.descartar(item)">
            <X />
          </Button>
        </template>
        <Progress v-else :model-value="item.progresso" class="flex-1" />
      </li>
    </ul>

    <ul v-if="fotos.length" class="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-4">
      <li
        v-for="(foto, i) in fotos"
        :key="foto.id"
        draggable="true"
        class="group bg-muted relative cursor-grab overflow-hidden rounded-lg border"
        :class="{ 'opacity-40': arrastada === i }"
        @dragstart="arrastada = i"
        @dragend="arrastada = null"
        @dragover.prevent
        @drop.prevent="soltarFoto(i)"
      >
        <img :src="foto.miniatura" :alt="`Foto ${i + 1}`" class="aspect-4/3 w-full object-cover" loading="lazy">
        <Badge v-if="i === 0" class="absolute top-2 left-2">
          Capa
        </Badge>
        <div class="bg-background flex justify-between p-1">
          <div>
            <Button type="button" size="icon-sm" variant="ghost" :disabled="i === 0" :aria-label="`Mover foto ${i + 1} para antes`" @click="mover(i, i - 1)">
              <ArrowLeft />
            </Button>
            <Button type="button" size="icon-sm" variant="ghost" :disabled="i === fotos.length - 1" :aria-label="`Mover foto ${i + 1} para depois`" @click="mover(i, i + 1)">
              <ArrowRight />
            </Button>
          </div>
          <Button type="button" size="icon-sm" variant="ghost" :aria-label="`Remover foto ${i + 1}`" @click="remover(foto)">
            <Trash2 />
          </Button>
        </div>
      </li>
    </ul>
  </div>
</template>
