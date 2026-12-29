<script setup lang="ts">
import { useForm } from 'vee-validate'
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { z } from 'zod'
import Campo from '@/components/Campo.vue'
import Marca from '@/components/Marca.vue'
import { Alert, AlertDescription } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { mensagemDe } from '@/lib/api'
import { esquema } from '@/lib/esquema'
import { useSessao } from '@/stores/sessao'

const sessao = useSessao()
const router = useRouter()
const route = useRoute()
const erro = ref('')

const { handleSubmit, isSubmitting } = useForm({
  validationSchema: esquema(z.object({
    email: z.string().min(1, 'Informe o e-mail'),
    senha: z.string().min(1, 'Informe a senha'),
  })),
  initialValues: { email: '', senha: '' },
})

const entrar = handleSubmit(async ({ email, senha }) => {
  erro.value = ''
  try {
    await sessao.entrar(email, senha)
    const voltar = String(route.query.voltar ?? '')
    // Só caminhos internos: "//site.com" levaria para fora.
    await router.push(/^\/[^/\\]/.test(voltar) ? voltar : sessao.inicio)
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
        <CardTitle><h1>Entrar no painel</h1></CardTitle>
      </CardHeader>
      <CardContent>
        <form class="space-y-4" novalidate @submit="entrar">
          <Alert v-if="erro" variant="destructive">
            <AlertDescription>{{ erro }}</AlertDescription>
          </Alert>
          <Campo v-slot="{ campo }" nome="email" rotulo="E-mail">
            <Input v-bind="campo" type="email" autocomplete="username" autofocus />
          </Campo>
          <Campo v-slot="{ campo }" nome="senha" rotulo="Senha">
            <Input v-bind="campo" type="password" autocomplete="current-password" />
          </Campo>
          <Button type="submit" size="lg" class="w-full" :disabled="isSubmitting">
            Entrar
          </Button>
          <p class="text-muted-foreground text-center text-xs">
            Esqueceu a senha? Peça um novo link ao administrador.
          </p>
        </form>
      </CardContent>
    </Card>
  </main>
</template>
