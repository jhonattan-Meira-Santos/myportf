<script setup lang="ts">
import { Button } from '@/components/ui/button'

const recarregar = () => location.reload()
</script>

<template>
  <main class="flex min-h-screen flex-col items-center justify-center gap-4 p-6 text-center">
    <h1 class="text-xl font-semibold">
      Não foi possível carregar a página
    </h1>
    <p class="text-muted-foreground text-sm">
      Verifique sua conexão e tente de novo.
    </p>
    <Button @click="recarregar">
      Tentar novamente
    </Button>
  </main>
</template>
