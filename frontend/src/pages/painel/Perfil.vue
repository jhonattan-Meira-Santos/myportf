<script setup lang="ts">
import { esquema } from '@/lib/esquema'
import type { Perfil } from '@/lib/tipos'
import { ExternalLink, UserRound } from '@lucide/vue'
import { useForm } from 'vee-validate'
import { ref, useTemplateRef } from 'vue'
import { toast } from 'vue-sonner'
import { z } from 'zod'
import Cabecalho from '@/components/Cabecalho.vue'
import Campo from '@/components/Campo.vue'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Textarea } from '@/components/ui/textarea'
import { api, enviarArquivo, ErroApi, mensagemDe } from '@/lib/api'

const perfil = ref<Perfil | null>(null)
const seletor = useTemplateRef<HTMLInputElement>('seletor')

const { handleSubmit, isSubmitting, setErrors, resetForm } = useForm({
  validationSchema: esquema(z.object({
    nomeExibicao: z.string().trim().min(1, 'Informe o nome').max(120, 'Máximo de 120 caracteres'),
    creci: z.string().trim().max(30, 'Máximo de 30 caracteres'),
    whatsapp: z.string().transform(v => v.replace(/\D/g, '')).pipe(z.string().regex(/^$|^\d{10,15}$/, 'Informe com DDD')),
    bio: z.string().trim().max(1000, 'Máximo de 1000 caracteres'),
  })),
  initialValues: { nomeExibicao: '', creci: '', whatsapp: '', bio: '' },
})

function aplicar(p: Perfil) {
  perfil.value = p
  resetForm({ values: { nomeExibicao: p.nomeExibicao, creci: p.creci ?? '', whatsapp: p.whatsapp ?? '', bio: p.bio ?? '' } })
}

async function carregar() {
  try {
    aplicar(await api.get('/api/painel/perfil'))
  }
  catch (e) {
    toast.error(mensagemDe(e))
  }
}
void carregar()

const salvar = handleSubmit(async (dados) => {
  try {
    aplicar(await api.put('/api/painel/perfil', dados))
    toast.success('Perfil salvo')
  }
  catch (e) {
    if (e instanceof ErroApi)
      setErrors(e.campos)
    toast.error(mensagemDe(e))
  }
})

async function trocarFoto(evento: Event) {
  const campo = evento.target as HTMLInputElement
  const arquivo = campo.files?.[0]
  campo.value = ''
  if (!arquivo || !perfil.value)
    return
  try {
    perfil.value.foto = (await enviarArquivo<Perfil>('/api/painel/perfil/foto', arquivo)).foto
    toast.success('Foto atualizada')
  }
  catch (e) {
    toast.error(mensagemDe(e))
  }
}
</script>

<template>
  <Cabecalho titulo="Perfil" descricao="O que os clientes veem na sua vitrine.">
    <Button v-if="perfil" variant="outline" as-child>
      <a :href="perfil.urlVitrine" target="_blank" rel="noopener"><ExternalLink /> Abrir vitrine</a>
    </Button>
  </Cabecalho>
  <Card v-if="perfil" class="max-w-xl">
    <CardContent>
      <div class="mb-6 flex items-center gap-4">
        <img v-if="perfil.foto" :src="perfil.foto" alt="Sua foto" class="size-20 rounded-full object-cover">
        <span v-else class="bg-muted text-muted-foreground flex size-20 items-center justify-center rounded-full"><UserRound class="size-8" /></span>
        <Button type="button" variant="outline" @click="seletor?.click()">
          Trocar foto
        </Button>
        <input ref="seletor" type="file" accept="image/jpeg,image/png,image/webp" class="hidden" @change="trocarFoto">
      </div>
      <form class="space-y-4" novalidate @submit="salvar">
        <Campo v-slot="{ campo }" nome="nomeExibicao" rotulo="Nome">
          <Input v-bind="campo" />
        </Campo>
        <Campo v-slot="{ campo }" nome="creci" rotulo="CRECI" opcional>
          <Input v-bind="campo" />
        </Campo>
        <Campo v-slot="{ campo }" nome="whatsapp" rotulo="WhatsApp" opcional ajuda="Com DDD. Aparece como botão de contato nos seus imóveis.">
          <Input v-bind="campo" type="tel" placeholder="(11) 99999-9999" />
        </Campo>
        <Campo v-slot="{ campo }" nome="bio" rotulo="Apresentação" opcional>
          <Textarea v-bind="campo" rows="4" maxlength="1000" />
        </Campo>
        <Button type="submit" :disabled="isSubmitting">
          Salvar perfil
        </Button>
      </form>
    </CardContent>
  </Card>
</template>
