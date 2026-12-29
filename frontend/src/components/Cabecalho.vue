<script setup lang="ts">
defineProps<{ titulo: string, descricao?: string }>()
</script>

<template>
  <div class="mb-6 flex flex-wrap items-start justify-between gap-3">
    <div>
      <h1 class="text-2xl font-semibold tracking-tight">
        {{ titulo }}
      </h1>
      <p v-if="descricao" class="text-muted-foreground mt-1 text-sm">
        {{ descricao }}
      </p>
    </div>
    <div class="flex flex-wrap gap-2">
      <slot />
    </div>
  </div>
</template>
