<script setup lang="ts">
import type { Integracao, Publicacao } from '@/lib/tipos'
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { toast } from 'vue-sonner'
import Cabecalho from '@/components/Cabecalho.vue'
import Confirmar from '@/components/Confirmar.vue'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Label } from '@/components/ui/label'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { api, mensagemDe } from '@/lib/api'

interface Opcoes {
  paginas: { id: string, nome: string, instagramUsuario: string | null }[]
  catalogos: { id: string, nome: string }[]
}

const route = useRoute()
const router = useRouter()
const integracao = ref<Integracao | null>(null)
const opcoes = ref<Opcoes | null>(null)
const paginaId = ref('')
const catalogoId = ref('')
const ocupado = ref(false)
const confirmarDesconexao = ref(false)

const RESULTADOS: Record<string, string> = {
  invalido: 'A autorização expirou. Conecte de novo.',
  cancelado: 'A autorização foi cancelada.',
  falha: 'A Meta não concluiu a autorização. Tente novamente.',
}

async function executar(acao: () => Promise<void>) {
  ocupado.value = true
  try {
    await acao()
  }
  catch (e) {
    toast.error(mensagemDe(e))
  }
  ocupado.value = false
}

function aplicar(nova: Integracao) {
  integracao.value = nova
  paginaId.value = nova.paginaId ?? ''
  catalogoId.value = nova.catalogoId ?? ''
}

const carregarOpcoes = () => executar(async () => {
  opcoes.value = await api.get<Opcoes>('/api/painel/integracoes/meta/opcoes')
  if (!paginaId.value && opcoes.value.paginas.length === 1)
    paginaId.value = opcoes.value.paginas[0]!.id
})

async function iniciar() {
  const resultado = String(route.query.resultado ?? '')
  if (resultado) {
    if (resultado === 'ok')
      toast.success('Conta conectada')
    else if (RESULTADOS[resultado])
      toast.error(RESULTADOS[resultado])
    await router.replace({ query: {} })
  }
  await executar(async () => aplicar(await api.get<Integracao>('/api/painel/integracoes')))
  if (integracao.value?.conectado && !integracao.value.reconectar)
    await carregarOpcoes()
}
void iniciar()

const conectar = () => executar(async () => {
  location.href = (await api.post<{ url: string }>('/api/painel/integracoes/meta/iniciar')).url
})

const salvar = () => executar(async () => {
  aplicar(await api.put<Integracao>('/api/painel/integracoes/meta/selecao', { paginaId: paginaId.value, catalogoId: catalogoId.value || null }))
  toast.success('Contas salvas')
})

const desconectar = () => executar(async () => {
  aplicar(await api.delete<Integracao>('/api/painel/integracoes/meta'))
  opcoes.value = null
})

const tentarRemocao = (p: Publicacao) => executar(async () => {
  await api.post(`/api/painel/integracoes/remocoes/${p.id}/tentar`)
  toast.success('Vamos tentar remover de novo')
})

const descartarRemocao = (p: Publicacao) => executar(async () => {
  await api.delete(`/api/painel/integracoes/remocoes/${p.id}`)
  aplicar(await api.get<Integracao>('/api/painel/integracoes'))
})

const data = (iso: string) => new Date(iso).toLocaleDateString('pt-BR')
</script>

<template>
  <Cabecalho titulo="Integrações" descricao="Conecte sua conta da Meta para publicar no Instagram, na Página do Facebook e no catálogo do WhatsApp." />

  <div v-if="integracao" class="max-w-2xl space-y-6">
    <Alert v-if="!integracao.disponivel">
      <AlertTitle>Integração indisponível</AlertTitle>
      <AlertDescription>O administrador ainda não configurou o app da Meta.</AlertDescription>
    </Alert>

    <Alert v-if="integracao.reconectar" variant="destructive">
      <AlertTitle>Reconecte sua conta</AlertTitle>
      <AlertDescription>A Meta recusou a autorização. As publicações pendentes continuam assim que você reconectar.</AlertDescription>
    </Alert>
    <Alert v-else-if="integracao.expiraEmBreve && integracao.tokenExpiraEm">
      <AlertTitle>A autorização vence em {{ data(integracao.tokenExpiraEm) }}</AlertTitle>
      <AlertDescription>Reconecte antes disso para não interromper o catálogo do WhatsApp.</AlertDescription>
    </Alert>

    <Card v-if="integracao.disponivel">
      <CardHeader>
        <CardTitle>Conta da Meta</CardTitle>
        <CardDescription>
          O Instagram precisa ser uma conta profissional ligada à sua Página do Facebook.
        </CardDescription>
      </CardHeader>
      <CardContent class="space-y-5">
        <form v-if="opcoes" class="space-y-4" @submit.prevent="salvar">
          <div class="space-y-2">
            <Label for="pagina">Página do Facebook e Instagram</Label>
            <NativeSelect id="pagina" v-model="paginaId" class="w-full">
              <NativeSelectOption value="" disabled>
                Escolha uma Página
              </NativeSelectOption>
              <NativeSelectOption v-for="p in opcoes.paginas" :key="p.id" :value="p.id">
                {{ p.nome }}{{ p.instagramUsuario ? ` (@${p.instagramUsuario})` : ' (sem Instagram ligado)' }}
              </NativeSelectOption>
            </NativeSelect>
            <p v-if="!opcoes.paginas.length" class="text-destructive text-sm">
              Nenhuma Página autorizada. Reconecte e selecione ao menos uma.
            </p>
          </div>
          <div class="space-y-2">
            <Label for="catalogo">Catálogo do WhatsApp</Label>
            <NativeSelect id="catalogo" v-model="catalogoId" class="w-full">
              <NativeSelectOption value="">
                Não usar
              </NativeSelectOption>
              <NativeSelectOption v-for="c in opcoes.catalogos" :key="c.id" :value="c.id">
                {{ c.nome }}
              </NativeSelectOption>
            </NativeSelect>
            <p class="text-muted-foreground text-sm">
              Para os imóveis aparecerem no WhatsApp, ligue este catálogo ao seu número no Gerenciador do WhatsApp. É preciso fazer isso uma vez.
            </p>
          </div>
          <Button type="submit" :disabled="ocupado || !paginaId">
            Salvar contas
          </Button>
        </form>
        <div class="flex flex-wrap gap-2" :class="{ 'border-t pt-4': opcoes }">
          <Button :variant="integracao.conectado && !integracao.reconectar ? 'outline' : 'default'" :disabled="ocupado" @click="conectar">
            {{ integracao.conectado ? 'Reconectar' : 'Conectar com a Meta' }}
          </Button>
          <Button v-if="integracao.conectado" variant="destructive" :disabled="ocupado" @click="confirmarDesconexao = true">
            Desconectar
          </Button>
        </div>
      </CardContent>
    </Card>

    <Card v-if="integracao.remocoesPendentes.length">
      <CardHeader>
        <CardTitle>Posts a remover</CardTitle>
        <CardDescription>De anúncios excluídos que ainda estão nas redes.</CardDescription>
      </CardHeader>
      <CardContent>
        <ul class="divide-y">
          <li v-for="p in integracao.remocoesPendentes" :key="p.id" class="flex flex-wrap items-center justify-between gap-3 py-3 text-sm">
            <div>
              <p class="font-medium">
                {{ p.titulo }}
              </p>
              <p class="text-muted-foreground">
                {{ p.canalRotulo }}
                <a v-if="p.link" :href="p.link" target="_blank" rel="noopener" class="text-primary hover:underline">ver post</a>
              </p>
              <p v-if="p.erro" class="text-destructive">
                {{ p.erro }}
              </p>
            </div>
            <div class="flex gap-2">
              <Button size="sm" variant="outline" :disabled="ocupado" @click="tentarRemocao(p)">
                Tentar de novo
              </Button>
              <Button size="sm" variant="ghost" :disabled="ocupado" @click="descartarRemocao(p)">
                Já apaguei
              </Button>
            </div>
          </li>
        </ul>
      </CardContent>
    </Card>
  </div>

  <Confirmar
    v-model:aberto="confirmarDesconexao" titulo="Desconectar a conta?"
    descricao="As autorizações são apagadas daqui. Os posts já publicados continuam nas redes, mas param de acompanhar as edições."
    acao="Desconectar" @confirmar="desconectar"
  />
</template>
