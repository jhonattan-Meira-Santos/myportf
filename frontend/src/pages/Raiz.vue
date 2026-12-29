<script setup lang="ts">
import Marca from '@/components/Marca.vue'
import { Button } from '@/components/ui/button'
import { useContexto } from '@/stores/contexto'

const contexto = useContexto()
</script>

<template>
  <main class="flex min-h-screen flex-col items-center justify-center gap-5 p-6 text-center">
    <Marca />
    <h1 class="max-w-xl text-3xl font-semibold tracking-tight text-balance">
      O portfólio de imóveis do corretor, com endereço próprio
    </h1>
    <Button size="lg" as-child>
      <a :href="contexto.urlPainel">Entrar no painel</a>
    </Button>
  </main>
</template>
