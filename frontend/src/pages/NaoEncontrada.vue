<script setup lang="ts">
import { Button } from '@/components/ui/button'
</script>

<template>
  <main class="flex min-h-[60vh] flex-col items-center justify-center gap-4 p-6 text-center">
    <h1 class="text-xl font-semibold">
      Página não encontrada
    </h1>
    <Button as-child>
      <RouterLink to="/">
        Ir para o início
      </RouterLink>
    </Button>
  </main>
</template>
