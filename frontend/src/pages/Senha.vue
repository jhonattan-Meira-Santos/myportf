<script setup lang="ts">
import { useForm } from 'vee-validate'
import { toast } from 'vue-sonner'
import { z } from 'zod'
import Cabecalho from '@/components/Cabecalho.vue'
import Campo from '@/components/Campo.vue'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { api, ErroApi, mensagemDe } from '@/lib/api'
import { esquema } from '@/lib/esquema'

const { handleSubmit, isSubmitting, setErrors, resetForm } = useForm({
  validationSchema: esquema(z.object({
    atual: z.string().min(1, 'Informe a senha atual'),
    nova: z.string().min(8, 'Use pelo menos 8 caracteres').max(72, 'Máximo de 72 caracteres'),
  })),
  initialValues: { atual: '', nova: '' },
})

const salvar = handleSubmit(async (dados) => {
  try {
    await api.put('/api/auth/senha', dados)
    resetForm()
    toast.success('Senha alterada. As outras sessões foram encerradas.')
  }
  catch (e) {
    if (e instanceof ErroApi)
      setErrors(e.campos)
    toast.error(mensagemDe(e))
  }
})
</script>

<template>
  <Cabecalho titulo="Senha" />
  <Card class="max-w-md">
    <CardContent>
      <form class="space-y-4" novalidate @submit="salvar">
        <Campo v-slot="{ campo }" nome="atual" rotulo="Senha atual">
          <Input v-bind="campo" type="password" autocomplete="current-password" />
        </Campo>
        <Campo v-slot="{ campo }" nome="nova" rotulo="Nova senha">
          <Input v-bind="campo" type="password" autocomplete="new-password" />
        </Campo>
        <Button type="submit" :disabled="isSubmitting">
          Alterar senha
        </Button>
      </form>
    </CardContent>
  </Card>
</template>
