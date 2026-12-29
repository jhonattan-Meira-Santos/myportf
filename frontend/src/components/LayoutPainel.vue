<script setup lang="ts">
import { Building2, Home, KeyRound, LogOut, Plug, Settings2, UserRound, Users } from '@lucide/vue'
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import Marca from '@/components/Marca.vue'
import { Button } from '@/components/ui/button'
import { useSessao } from '@/stores/sessao'

const sessao = useSessao()
const router = useRouter()

const itens = computed(() => sessao.papel === 'ADMIN'
  ? [
      { para: '/admin/corretores', rotulo: 'Corretores', icone: Users },
      { para: '/admin/meta', rotulo: 'App da Meta', icone: Settings2 },
      { para: '/admin/senha', rotulo: 'Senha', icone: KeyRound },
    ]
  : [
      { para: '/painel/anuncios', rotulo: 'Anúncios', icone: Home },
      { para: '/painel/condominios', rotulo: 'Condomínios', icone: Building2 },
      { para: '/painel/integracoes', rotulo: 'Integrações', icone: Plug },
      { para: '/painel/perfil', rotulo: 'Perfil', icone: UserRound },
      { para: '/painel/senha', rotulo: 'Senha', icone: KeyRound },
    ])

async function sair() {
  await sessao.sair()
  await router.push('/entrar')
}
</script>

<template>
  <div class="bg-muted/40 min-h-screen md:grid md:grid-cols-[15rem_1fr]">
    <aside class="bg-background border-b md:sticky md:top-0 md:flex md:h-screen md:flex-col md:border-r md:border-b-0">
      <div class="flex items-center justify-between px-4 py-3 md:py-5">
        <Marca />
        <Button variant="ghost" size="icon" class="md:hidden" aria-label="Sair" @click="sair">
          <LogOut />
        </Button>
      </div>
      <nav class="flex gap-1 overflow-x-auto px-3 pb-2 md:flex-col" aria-label="Principal">
        <RouterLink
          v-for="item in itens"
          :key="item.para"
          :to="item.para"
          class="text-muted-foreground hover:bg-muted hover:text-foreground flex shrink-0 items-center gap-2.5 rounded-lg px-3 py-2 text-sm font-medium transition-colors"
          :class="{ 'bg-primary/10! text-primary!': $route.path.startsWith(item.para) }"
        >
          <component :is="item.icone" class="size-4" />
          {{ item.rotulo }}
        </RouterLink>
      </nav>
      <div class="mt-auto hidden border-t p-3 md:block">
        <p class="truncate px-3 pb-2 text-sm">
          {{ sessao.nome }}
        </p>
        <Button variant="ghost" class="w-full justify-start" @click="sair">
          <LogOut /> Sair
        </Button>
      </div>
    </aside>
    <main class="mx-auto w-full max-w-5xl px-4 py-6 md:px-8 md:py-8">
      <RouterView :key="$route.path" />
    </main>
  </div>
</template>
