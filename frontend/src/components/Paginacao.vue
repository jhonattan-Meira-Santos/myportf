<script setup lang="ts">
import { Button } from '@/components/ui/button'

defineProps<{ pagina: number, totalPaginas: number }>()
defineEmits<{ mudar: [pagina: number] }>()
</script>

<template>
  <nav v-if="totalPaginas > 1" class="mt-8 flex items-center justify-center gap-3 text-sm" aria-label="Paginação">
    <Button variant="outline" :disabled="pagina === 0" @click="$emit('mudar', pagina - 1)">
      Anterior
    </Button>
    <span class="text-muted-foreground">Página {{ pagina + 1 }} de {{ totalPaginas }}</span>
    <Button variant="outline" :disabled="pagina + 1 >= totalPaginas" @click="$emit('mudar', pagina + 1)">
      Próxima
    </Button>
  </nav>
</template>
