<script setup lang="ts">
import { useForm } from 'vee-validate'
import { onMounted, ref } from 'vue'
import { toast } from 'vue-sonner'
import { z } from 'zod'
import Cabecalho from '@/components/Cabecalho.vue'
import Campo from '@/components/Campo.vue'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { api, ErroApi, mensagemDe } from '@/lib/api'
import { esquema } from '@/lib/esquema'

interface Configuracao { configurado: boolean, appId: string | null, configId: string | null, urlRetorno: string }

const atual = ref<Configuracao | null>(null)
const soNumeros = /^\d{5,30}$/

const { handleSubmit, isSubmitting, setErrors, resetForm } = useForm({
  validationSchema: esquema(z.object({
    appId: z.string().trim().regex(soNumeros, 'O ID do app tem só números'),
    appSecret: z.string().max(100, 'Chave muito longa'),
    configId: z.string().trim().refine(v => v === '' || soNumeros.test(v), 'O ID da configuração tem só números'),
  })),
  initialValues: { appId: '', appSecret: '', configId: '' },
})

function aplicar(c: Configuracao) {
  atual.value = c
  resetForm({ values: { appId: c.appId ?? '', appSecret: '', configId: c.configId ?? '' } })
}

onMounted(async () => {
  try {
    aplicar(await api.get('/api/admin/meta'))
  }
  catch (e) {
    toast.error(mensagemDe(e))
  }
})

const salvar = handleSubmit(async (dados) => {
  try {
    aplicar(await api.put('/api/admin/meta', dados))
    toast.success('Configuração salva')
  }
  catch (e) {
    if (e instanceof ErroApi)
      setErrors(e.campos)
    toast.error(mensagemDe(e))
  }
})
</script>

<template>
  <Cabecalho titulo="App da Meta" descricao="O app usado por todos os corretores para conectar Instagram, Facebook e WhatsApp.">
    <Badge v-if="atual" :variant="atual.configurado ? 'secondary' : 'outline'">
      {{ atual.configurado ? 'Configurado' : 'Não configurado' }}
    </Badge>
  </Cabecalho>
  <Card v-if="atual" class="max-w-xl">
    <CardContent>
      <form class="space-y-4" novalidate @submit="salvar">
        <div class="space-y-2">
          <Label for="retorno">URL de redirecionamento</Label>
          <Input id="retorno" :model-value="atual.urlRetorno" readonly @focus="($event.target as HTMLInputElement).select()" />
          <p class="text-muted-foreground text-sm">
            Cadastre este endereço no app, em Login do Facebook, "URIs de redirecionamento do OAuth válidos".
          </p>
        </div>
        <Campo v-slot="{ campo }" nome="appId" rotulo="ID do app">
          <Input v-bind="campo" inputmode="numeric" autocomplete="off" />
        </Campo>
        <Campo
          v-slot="{ campo }" nome="appSecret" rotulo="Chave secreta do app"
          :ajuda="atual.configurado ? 'Já salva e criptografada. Preencha só para trocar.' : 'Será criptografada antes de ir para o banco.'"
        >
          <Input v-bind="campo" type="password" autocomplete="off" />
        </Campo>
        <Campo
          v-slot="{ campo }" nome="configId" rotulo="ID da configuração" opcional
          ajuda="Necessário se o app usa o Login do Facebook para Empresas."
        >
          <Input v-bind="campo" inputmode="numeric" autocomplete="off" />
        </Campo>
        <Button type="submit" :disabled="isSubmitting">
          Salvar
        </Button>
      </form>
    </CardContent>
  </Card>
</template>
