<script setup lang="ts">
import type { Vitrine } from '@/lib/tipos'
import { MessageCircle, UserRound } from '@lucide/vue'
import { provide, ref } from 'vue'
import { Button } from '@/components/ui/button'
import { api, mensagemDe } from '@/lib/api'
import { linkWhatsapp } from '@/lib/formato'
import { chaveVitrine } from './vitrine'

const vitrine = ref<Vitrine | null>(null)
const erro = ref('')
provide(chaveVitrine, vitrine)

async function carregar() {
  try {
    vitrine.value = await api.get('/api/vitrine')
  }
  catch (e) {
    erro.value = mensagemDe(e)
  }
}
void carregar()
</script>

<template>
  <main v-if="erro" class="flex min-h-screen flex-col items-center justify-center p-6 text-center">
    <h1 class="text-xl font-semibold">
      {{ erro }}
    </h1>
  </main>
  <div v-else-if="vitrine" class="flex min-h-screen flex-col">
    <header class="bg-background/90 sticky top-0 z-20 border-b backdrop-blur">
      <div class="mx-auto flex max-w-6xl items-center justify-between gap-4 px-4 py-3">
        <RouterLink to="/" class="flex min-w-0 items-center gap-3">
          <img v-if="vitrine.foto" :src="vitrine.foto" alt="" class="size-10 rounded-full object-cover">
          <span v-else class="bg-primary/10 text-primary flex size-10 shrink-0 items-center justify-center rounded-full"><UserRound class="size-5" /></span>
          <span class="min-w-0">
            <span class="block truncate font-semibold">{{ vitrine.nome }}</span>
            <span v-if="vitrine.creci" class="text-muted-foreground block text-xs">CRECI {{ vitrine.creci }}</span>
          </span>
        </RouterLink>
        <Button v-if="vitrine.whatsapp" size="lg" as-child>
          <a :href="linkWhatsapp(vitrine.whatsapp, 'Olá! Vi seus imóveis no site e gostaria de mais informações.')" target="_blank" rel="noopener"><MessageCircle /> WhatsApp</a>
        </Button>
      </div>
    </header>
    <div class="flex-1">
      <RouterView />
    </div>
    <footer class="text-muted-foreground border-t py-6 text-center text-sm">
      {{ vitrine.nome }}<template v-if="vitrine.creci">
        · CRECI {{ vitrine.creci }}
      </template>
    </footer>
  </div>
</template>
