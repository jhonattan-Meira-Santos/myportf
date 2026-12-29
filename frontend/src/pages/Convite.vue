<script setup lang="ts">
import { useForm } from 'vee-validate'
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { toast } from 'vue-sonner'
import { z } from 'zod'
import Campo from '@/components/Campo.vue'
import Marca from '@/components/Marca.vue'
import { Alert, AlertDescription } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { api, mensagemDe } from '@/lib/api'
import { esquema } from '@/lib/esquema'

const route = useRoute()
const router = useRouter()
const url = `/api/auth/convite/${encodeURIComponent(String(route.params.token))}`
const convite = ref<{ nome: string, email: string } | null>(null)
const erro = ref('')

const { handleSubmit, isSubmitting } = useForm({
  validationSchema: esquema(z.object({
    senha: z.string().min(8, 'Use pelo menos 8 caracteres').max(72, 'Máximo de 72 caracteres'),
    confirmacao: z.string(),
  }).refine(d => d.senha === d.confirmacao, { path: ['confirmacao'], message: 'As senhas não são iguais' })),
  initialValues: { senha: '', confirmacao: '' },
})

onMounted(async () => {
  try {
    convite.value = await api.get(url)
  }
  catch (e) {
    erro.value = mensagemDe(e)
  }
})

const salvar = handleSubmit(async ({ senha }) => {
  try {
    await api.post(url, { senha })
    toast.success('Senha definida. Agora é só entrar.')
    await router.push('/entrar')
  }
  catch (e) {
    erro.value = mensagemDe(e)
  }
})
</script>

<template>
  <main class="bg-muted/40 flex min-h-screen flex-col items-center justify-center gap-6 p-4">
    <Marca />
    <Card class="w-full max-w-sm">
      <CardHeader>
        <CardTitle><h1>Defina sua senha</h1></CardTitle>
        <CardDescription v-if="convite">
          {{ convite.nome }}, você vai entrar com {{ convite.email }}.
        </CardDescription>
      </CardHeader>
      <CardContent>
        <Alert v-if="erro" variant="destructive" class="mb-4">
          <AlertDescription>{{ erro }}</AlertDescription>
        </Alert>
        <form v-if="convite" class="space-y-4" novalidate @submit="salvar">
          <Campo v-slot="{ campo }" nome="senha" rotulo="Nova senha">
            <Input v-bind="campo" type="password" autocomplete="new-password" />
          </Campo>
          <Campo v-slot="{ campo }" nome="confirmacao" rotulo="Repita a senha">
            <Input v-bind="campo" type="password" autocomplete="new-password" />
          </Campo>
          <Button type="submit" size="lg" class="w-full" :disabled="isSubmitting">
            Salvar senha
          </Button>
        </form>
      </CardContent>
    </Card>
  </main>
</template>
