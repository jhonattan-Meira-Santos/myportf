<script setup lang="ts">
import { useField } from 'vee-validate'
import { computed, useId } from 'vue'
import { Field, FieldDescription, FieldError, FieldLabel } from '@/components/ui/field'

/** Rótulo, ajuda e erro ligados a um campo do formulário vee-validate mais próximo. */
const props = defineProps<{ nome: string, rotulo: string, ajuda?: string, opcional?: boolean }>()

const id = useId()
const { value, errorMessage, setValue } = useField<any>(() => props.nome)

const campo = computed(() => ({
  id,
  'modelValue': value.value,
  'onUpdate:modelValue': (v: unknown) => setValue(v, errorMessage.value !== undefined),
  'aria-invalid': errorMessage.value ? true : undefined,
  'aria-describedby': errorMessage.value ? `${id}-erro` : undefined,
}))
</script>

<template>
  <Field :data-invalid="errorMessage ? true : undefined">
    <FieldLabel :for="id">
      {{ rotulo }}
      <span v-if="opcional" class="text-muted-foreground font-normal">(opcional)</span>
    </FieldLabel>
    <slot :campo="campo" />
    <FieldDescription v-if="ajuda">
      {{ ajuda }}
    </FieldDescription>
    <FieldError v-if="errorMessage" :id="`${id}-erro`">
      {{ errorMessage }}
    </FieldError>
  </Field>
</template>
