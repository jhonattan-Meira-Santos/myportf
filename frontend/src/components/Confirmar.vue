<script setup lang="ts">
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from '@/components/ui/alert-dialog'

defineProps<{ titulo: string, descricao: string, acao: string }>()
defineEmits<{ confirmar: [] }>()
const aberto = defineModel<boolean>('aberto', { required: true })
</script>

<template>
  <AlertDialog v-model:open="aberto">
    <AlertDialogContent>
      <AlertDialogHeader>
        <AlertDialogTitle>{{ titulo }}</AlertDialogTitle>
        <AlertDialogDescription>{{ descricao }}</AlertDialogDescription>
      </AlertDialogHeader>
      <AlertDialogFooter>
        <AlertDialogCancel>Cancelar</AlertDialogCancel>
        <AlertDialogAction @click="$emit('confirmar')">
          {{ acao }}
        </AlertDialogAction>
      </AlertDialogFooter>
    </AlertDialogContent>
  </AlertDialog>
</template>
