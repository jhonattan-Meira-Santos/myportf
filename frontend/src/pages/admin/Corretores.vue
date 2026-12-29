<script setup lang="ts">
import { esquema } from '@/lib/esquema'
import type { CorretorAdmin } from '@/lib/tipos'
import { Copy, ExternalLink, Plus } from '@lucide/vue'
import { useForm } from 'vee-validate'
import { computed, onMounted, ref } from 'vue'
import { toast } from 'vue-sonner'
import { z } from 'zod'
import Cabecalho from '@/components/Cabecalho.vue'
import Campo from '@/components/Campo.vue'
import Confirmar from '@/components/Confirmar.vue'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { api, ErroApi, mensagemDe } from '@/lib/api'
import { useContexto } from '@/stores/contexto'

const contexto = useContexto()
const corretores = ref<CorretorAdmin[] | null>(null)
const criando = ref(false)
const link = ref('')
const linkAberto = ref(false)
const suspender = ref<CorretorAdmin | null>(null)
const confirmando = computed({ get: () => suspender.value !== null, set: v => !v && (suspender.value = null) })

const { handleSubmit, isSubmitting, setErrors, resetForm, values } = useForm({
  validationSchema: esquema(z.object({
    nome: z.string().trim().min(1, 'Informe o nome').max(120, 'Máximo de 120 caracteres'),
    email: z.string().trim().email('E-mail inválido'),
    slug: z.string().regex(/^[a-z0-9][a-z0-9-]{1,61}[a-z0-9]$/, 'Use de 3 a 63 letras minúsculas, números e hífens'),
    creci: z.string().max(30, 'Máximo de 30 caracteres'),
  })),
  initialValues: { nome: '', email: '', slug: '', creci: '' },
})

const previa = computed(() => contexto.modeloUrlVitrine.replace('{slug}', values.slug || 'corretor-um'))

onMounted(carregar)

async function carregar() {
  try {
    corretores.value = await api.get('/api/admin/corretores')
  }
  catch (e) {
    toast.error(mensagemDe(e))
  }
}

function abrirNovo() {
  resetForm()
  criando.value = true
}

const criar = handleSubmit(async (dados) => {
  try {
    const { linkConvite } = await api.post<{ linkConvite: string }>('/api/admin/corretores', dados)
    criando.value = false
    mostrarLink(linkConvite)
    await carregar()
  }
  catch (e) {
    if (e instanceof ErroApi)
      setErrors(e.campos)
    toast.error(mensagemDe(e))
  }
})

async function novoLink(corretor: CorretorAdmin) {
  try {
    mostrarLink((await api.post<{ linkConvite: string }>(`/api/admin/corretores/${corretor.id}/convite`)).linkConvite)
  }
  catch (e) {
    toast.error(mensagemDe(e))
  }
}

async function alterarSituacao(corretor: CorretorAdmin, ativo: boolean) {
  try {
    await api.put(`/api/admin/corretores/${corretor.id}/situacao`, { ativo })
    await carregar()
  }
  catch (e) {
    toast.error(mensagemDe(e))
  }
}

function mostrarLink(url: string) {
  link.value = url
  linkAberto.value = true
}

async function copiar() {
  try {
    await navigator.clipboard.writeText(link.value)
    toast.success('Link copiado')
  }
  catch {
    toast.error('Não foi possível copiar. Selecione o link e copie manualmente.')
  }
}
</script>

<template>
  <Cabecalho titulo="Corretores" descricao="Cada corretor tem o próprio endereço e só gerencia os próprios anúncios.">
    <Button @click="abrirNovo">
      <Plus /> Novo corretor
    </Button>
  </Cabecalho>

  <p v-if="corretores?.length === 0" class="text-muted-foreground rounded-xl border border-dashed p-10 text-center text-sm">
    Nenhum corretor cadastrado.
  </p>
  <div class="space-y-3">
    <Card v-for="c in corretores" :key="c.id">
      <CardContent class="flex flex-wrap items-center justify-between gap-4">
        <div class="min-w-0">
          <div class="flex flex-wrap items-center gap-2">
            <h2 class="font-medium">
              {{ c.nome }}
            </h2>
            <Badge v-if="!c.ativo" variant="destructive">
              Suspenso
            </Badge>
            <Badge v-else-if="!c.acessoAtivado" variant="outline">
              Aguardando primeiro acesso
            </Badge>
          </div>
          <p class="text-muted-foreground mt-1 text-sm break-all">
            {{ c.email }}<template v-if="c.creci">
              · CRECI {{ c.creci }}
            </template>
          </p>
          <a :href="c.urlVitrine" target="_blank" rel="noopener" class="text-primary mt-1 inline-flex items-center gap-1 text-sm hover:underline">
            {{ c.urlVitrine }} <ExternalLink class="size-3.5" />
          </a>
        </div>
        <div class="flex gap-2">
          <Button v-if="c.ativo" variant="outline" @click="novoLink(c)">
            Gerar link de acesso
          </Button>
          <Button v-if="c.ativo" variant="destructive" @click="suspender = c">
            Suspender
          </Button>
          <Button v-else variant="outline" @click="alterarSituacao(c, true)">
            Reativar
          </Button>
        </div>
      </CardContent>
    </Card>
  </div>

  <Dialog v-model:open="criando">
    <DialogContent>
      <DialogHeader>
        <DialogTitle>Novo corretor</DialogTitle>
        <DialogDescription>Ao salvar, você recebe um link para o corretor definir a senha.</DialogDescription>
      </DialogHeader>
      <form class="space-y-4" novalidate @submit="criar">
        <Campo v-slot="{ campo }" nome="nome" rotulo="Nome">
          <Input v-bind="campo" />
        </Campo>
        <Campo v-slot="{ campo }" nome="email" rotulo="E-mail">
          <Input v-bind="campo" type="email" />
        </Campo>
        <Campo v-slot="{ campo }" nome="slug" rotulo="Endereço da vitrine" :ajuda="`${previa} (não muda depois)`">
          <Input v-bind="campo" autocapitalize="none" spellcheck="false" />
        </Campo>
        <Campo v-slot="{ campo }" nome="creci" rotulo="CRECI" opcional>
          <Input v-bind="campo" />
        </Campo>
        <DialogFooter>
          <Button type="submit" :disabled="isSubmitting">
            Criar corretor
          </Button>
        </DialogFooter>
      </form>
    </DialogContent>
  </Dialog>

  <Dialog v-model:open="linkAberto">
    <DialogContent>
      <DialogHeader>
        <DialogTitle>Link de acesso</DialogTitle>
        <DialogDescription>
          Envie ao corretor. Vale por 7 dias, funciona uma vez e não será exibido de novo.
        </DialogDescription>
      </DialogHeader>
      <div class="flex gap-2">
        <Input :model-value="link" readonly aria-label="Link de acesso" @focus="($event.target as HTMLInputElement).select()" />
        <Button @click="copiar">
          <Copy /> Copiar
        </Button>
      </div>
    </DialogContent>
  </Dialog>

  <Confirmar
    v-model:aberto="confirmando"
    :titulo="`Suspender ${suspender?.nome}?`"
    descricao="O corretor perde o acesso, a vitrine sai do ar e a sincronização é pausada. Os posts já feitos nas redes continuam lá. Você pode reativar depois."
    acao="Suspender"
    @confirmar="suspender && alterarSituacao(suspender, false)"
  />
</template>
