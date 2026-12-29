<script setup lang="ts">
import { computed } from 'vue'
import { Input } from '@/components/ui/input'
import { centavosParaValor, valorParaTexto } from '@/lib/formato'

defineOptions({ inheritAttrs: false })
const valor = defineModel<number | null>({ required: true })
const texto = computed(() => valorParaTexto(valor.value))
</script>

<template>
  <div class="relative">
    <span class="text-muted-foreground pointer-events-none absolute inset-y-0 left-2.5 flex items-center text-sm">R$</span>
    <Input
      v-bind="$attrs"
      class="pl-9"
      inputmode="numeric"
      autocomplete="off"
      placeholder="0,00"
      :model-value="texto"
      @update:model-value="valor = centavosParaValor(String($event))"
    />
  </div>
</template>
