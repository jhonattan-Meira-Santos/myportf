<script setup lang="ts">
import { esquema } from '@/lib/esquema'
import type { Anuncio, Canal, Condominio, Integracao } from '@/lib/tipos'
import { ExternalLink, RotateCw, Trash2 } from '@lucide/vue'
import { useIntervalFn } from '@vueuse/core'
import { useField, useForm } from 'vee-validate'
import { computed, ref } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import { toast } from 'vue-sonner'
import Cabecalho from '@/components/Cabecalho.vue'
import Campo from '@/components/Campo.vue'
import CampoMoeda from '@/components/CampoMoeda.vue'
import Confirmar from '@/components/Confirmar.vue'
import GerenciadorDeFotos from '@/components/GerenciadorDeFotos.vue'
import SituacaoCanal from '@/components/SituacaoCanal.vue'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Checkbox } from '@/components/ui/checkbox'
import { FieldError } from '@/components/ui/field'
import { Input } from '@/components/ui/input'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { Switch } from '@/components/ui/switch'
import { Textarea } from '@/components/ui/textarea'
import { anuncioSchema, paraApi, valoresIniciais } from '@/lib/anuncioForm'
import { api, ErroApi, mensagemDe } from '@/lib/api'
import { rotuloEncerrado, TIPOS_IMOVEL, UFS } from '@/lib/formato'

const route = useRoute()
const router = useRouter()
const id = route.params.id ? Number(route.params.id) : null
const base = `/api/painel/anuncios/${id}`

const anuncio = ref<Anuncio | null>(null)
const condominios = ref<Condominio[]>([])
const integracao = ref<Integracao | null>(null)
const carregado = ref(false)
const confirmarExclusao = ref(false)
const confirmarDespublicar = ref(false)

const { handleSubmit, isSubmitting, meta, setErrors, resetForm, values } = useForm({
  validationSchema: esquema(anuncioSchema),
  initialValues: valoresIniciais(),
})
const { value: canais, errorMessage: erroCanais } = useField<Canal[]>('canais')

const publicado = computed(() => anuncio.value?.status === 'PUBLICADO')
const vinculadas = computed(() => anuncio.value?.publicacoes.filter(p => p.situacao !== 'DESVINCULADO') ?? [])

const opcoesDeCanal = computed(() => {
  const i = integracao.value
  const opcoes: { canal: Canal, rotulo: string, conta: string | null, edicao: string }[] = [
    { canal: 'INSTAGRAM', rotulo: 'Instagram', conta: i?.instagramUsuario ? `@${i.instagramUsuario}` : null, edicao: 'Edições viram um comentário no post, porque o Instagram não permite alterá-lo.' },
    { canal: 'FACEBOOK', rotulo: 'Página do Facebook', conta: i?.paginaNome ?? null, edicao: 'Edições atualizam o texto do post. As fotos do post não mudam.' },
    { canal: 'WHATSAPP', rotulo: 'Catálogo do WhatsApp', conta: i?.catalogoNome ?? null, edicao: 'Edições atualizam o item do catálogo.' },
  ]
  return opcoes.map((o) => {
    const semValor = o.canal === 'WHATSAPP' && values.valor === null
    const marcado = canais.value.includes(o.canal)
    return {
      ...o,
      marcado,
      // Um canal já marcado sempre pode ser desmarcado.
      bloqueado: !marcado && (!o.conta || semValor),
      aviso: !o.conta ? 'Conta não conectada.' : semValor ? 'Exige um valor no anúncio.' : `Publica em ${o.conta}. ${o.edicao}`,
    }
  })
})

async function carregar() {
  try {
    const [lista, situacao, existente] = await Promise.all([
      api.get<Condominio[]>('/api/painel/condominios'),
      api.get<Integracao>('/api/painel/integracoes'),
      id ? api.get<Anuncio>(base) : null,
    ])
    condominios.value = lista
    integracao.value = situacao
    if (existente)
      aplicar(existente)
    carregado.value = true
  }
  catch (e) {
    toast.error(mensagemDe(e))
    await router.replace('/painel/anuncios')
  }
}
void carregar()

function aplicar(novo: Anuncio) {
  anuncio.value = novo
  resetForm({ values: valoresIniciais(novo) })
}

function alternarCanal(canal: Canal, ligar: boolean) {
  canais.value = ligar ? [...canais.value, canal] : canais.value.filter(c => c !== canal)
}

const salvar = handleSubmit(async (dados) => {
  try {
    if (id) {
      aplicar(await api.put<Anuncio>(base, paraApi(dados)))
      toast.success('Anúncio salvo')
    }
    else {
      const criado = await api.post<Anuncio>('/api/painel/anuncios', paraApi(dados))
      resetForm({ values: dados })
      toast.success('Rascunho salvo. Agora adicione as fotos.')
      await router.replace(`/painel/anuncios/${criado.id}`)
    }
  }
  catch (e) {
    if (e instanceof ErroApi)
      setErrors(e.campos)
    toast.error(mensagemDe(e))
  }
}, () => {
  toast.error('Confira os campos destacados.')
  requestAnimationFrame(() => document.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus())
})

/** Ações que não passam pelo formulário: preservam o que ainda não foi salvo. */
async function executar(acao: () => Promise<Anuncio>, sucesso: string) {
  try {
    const novo = await acao()
    if (meta.value.dirty)
      anuncio.value = novo
    else
      aplicar(novo)
    toast.success(sucesso)
  }
  catch (e) {
    toast.error(mensagemDe(e))
  }
}

const publicar = () => executar(() => api.post(`${base}/publicar`), 'Anúncio publicado')
const despublicar = () => executar(() => api.post(`${base}/despublicar`), 'O anúncio voltou a ser rascunho')
const tentar = (canal: Canal) => executar(() => api.post(`${base}/publicacoes/${canal}/tentar`), 'Vamos tentar de novo')

async function excluir() {
  try {
    await api.delete(base)
    resetForm({ values: values as any })
    toast.success('Anúncio excluído')
    await router.replace('/painel/anuncios')
  }
  catch (e) {
    toast.error(mensagemDe(e))
  }
}

// Acompanha a sincronização enquanto houver algo pendente.
useIntervalFn(async () => {
  if (document.hidden || !vinculadas.value.some(p => p.situacao === 'PENDENTE'))
    return
  const novo = await api.get<Anuncio>(base).catch(() => null)
  if (novo && anuncio.value)
    anuncio.value.publicacoes = novo.publicacoes
}, 5000)

onBeforeRouteLeave(() => !meta.value.dirty || isSubmitting.value || confirm('Há alterações não salvas. Sair mesmo assim?'))
</script>

<template>
  <Cabecalho :titulo="id ? 'Editar anúncio' : 'Novo anúncio'">
    <template v-if="anuncio">
      <Button v-if="publicado" variant="outline" as-child>
        <a :href="anuncio.urlPublica" target="_blank" rel="noopener"><ExternalLink /> Ver na vitrine</a>
      </Button>
      <Button v-if="publicado" variant="outline" @click="confirmarDespublicar = true">
        Despublicar
      </Button>
      <Button v-else :disabled="!anuncio.fotos.length || meta.dirty" @click="publicar">
        Publicar
      </Button>
    </template>
  </Cabecalho>

  <div v-if="carregado" class="space-y-6">
    <div v-if="anuncio" class="flex flex-wrap items-center gap-2 text-sm">
      <Badge :variant="publicado ? 'default' : 'outline'">
        {{ publicado ? 'Publicado' : 'Rascunho' }}
      </Badge>
      <span v-if="!publicado" class="text-muted-foreground">
        {{ !anuncio.fotos.length ? 'Adicione pelo menos uma foto para publicar.' : meta.dirty ? 'Salve as alterações para publicar.' : 'Pronto para publicar.' }}
      </span>
    </div>

    <Card v-if="anuncio">
      <CardHeader>
        <CardTitle>Fotos</CardTitle>
        <CardDescription>A primeira é a capa. Arraste ou use as setas para ordenar.</CardDescription>
      </CardHeader>
      <CardContent>
        <GerenciadorDeFotos v-model="anuncio.fotos" :anuncio-id="anuncio.id" />
      </CardContent>
    </Card>

    <form class="space-y-6" novalidate @submit="salvar">
      <Card>
        <CardHeader><CardTitle>Imóvel</CardTitle></CardHeader>
        <CardContent class="grid gap-4 sm:grid-cols-6">
          <Campo v-slot="{ campo }" nome="titulo" rotulo="Título" class="sm:col-span-6">
            <Input v-bind="campo" maxlength="120" />
          </Campo>
          <Campo v-slot="{ campo }" nome="descricao" rotulo="Descrição" class="sm:col-span-6">
            <Textarea v-bind="campo" rows="6" maxlength="5000" />
          </Campo>
          <Campo v-slot="{ campo }" nome="finalidade" rotulo="Finalidade" class="sm:col-span-3">
            <NativeSelect v-bind="campo" class="w-full">
              <NativeSelectOption value="VENDA">
                Venda
              </NativeSelectOption>
              <NativeSelectOption value="ALUGUEL">
                Aluguel
              </NativeSelectOption>
            </NativeSelect>
          </Campo>
          <Campo v-slot="{ campo }" nome="tipoImovel" rotulo="Tipo" class="sm:col-span-3">
            <NativeSelect v-bind="campo" class="w-full">
              <NativeSelectOption value="" disabled>
                Escolha
              </NativeSelectOption>
              <NativeSelectOption v-for="(rotulo, tipo) in TIPOS_IMOVEL" :key="tipo" :value="tipo">
                {{ rotulo }}
              </NativeSelectOption>
            </NativeSelect>
          </Campo>
          <Campo v-slot="{ campo }" nome="quartos" rotulo="Quartos" class="sm:col-span-2">
            <Input v-bind="campo" type="number" min="0" max="99" />
          </Campo>
          <Campo v-slot="{ campo }" nome="banheiros" rotulo="Banheiros" class="sm:col-span-2">
            <Input v-bind="campo" type="number" min="0" max="99" />
          </Campo>
          <Campo v-slot="{ campo }" nome="vagas" rotulo="Vagas" class="sm:col-span-2">
            <Input v-bind="campo" type="number" min="0" max="99" />
          </Campo>
          <Campo v-slot="{ campo }" nome="disponivel" rotulo="Disponível" class="sm:col-span-6" :ajuda="`Desligue quando o imóvel for ${rotuloEncerrado(values.finalidade ?? 'VENDA').toLowerCase()}. Ele continua na vitrine com um selo.`">
            <Switch v-bind="campo" />
          </Campo>
        </CardContent>
      </Card>

      <Card>
        <CardHeader><CardTitle>Valores</CardTitle></CardHeader>
        <CardContent class="grid gap-4 sm:grid-cols-2">
          <Campo v-slot="{ campo }" nome="valor" :rotulo="values.finalidade === 'ALUGUEL' ? 'Aluguel mensal' : 'Valor de venda'" opcional ajuda="Em branco aparece como “Valor sob consulta”.">
            <CampoMoeda v-bind="campo" />
          </Campo>
          <Campo v-slot="{ campo }" nome="valorCondominio" rotulo="Condomínio mensal" opcional>
            <CampoMoeda v-bind="campo" />
          </Campo>
          <Campo v-slot="{ campo }" nome="valorIptu" rotulo="IPTU" opcional>
            <CampoMoeda v-bind="campo" />
          </Campo>
          <Campo v-if="values.valorIptu !== null" v-slot="{ campo }" nome="iptuPeriodicidade" rotulo="Cobrança do IPTU">
            <NativeSelect v-bind="campo" class="w-full">
              <NativeSelectOption value="ANUAL">
                Anual
              </NativeSelectOption>
              <NativeSelectOption value="MENSAL">
                Mensal
              </NativeSelectOption>
            </NativeSelect>
          </Campo>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Endereço</CardTitle>
          <CardDescription>A vitrine mostra o endereço completo. Nos posts vão só bairro, cidade e UF.</CardDescription>
        </CardHeader>
        <CardContent class="grid gap-4 sm:grid-cols-6">
          <Campo v-slot="{ campo }" nome="logradouro" rotulo="Logradouro" class="sm:col-span-4">
            <Input v-bind="campo" />
          </Campo>
          <Campo v-slot="{ campo }" nome="numero" rotulo="Número" opcional class="sm:col-span-2">
            <Input v-bind="campo" />
          </Campo>
          <Campo v-slot="{ campo }" nome="complemento" rotulo="Complemento" opcional class="sm:col-span-3">
            <Input v-bind="campo" />
          </Campo>
          <Campo v-slot="{ campo }" nome="bairro" rotulo="Bairro" class="sm:col-span-3">
            <Input v-bind="campo" />
          </Campo>
          <Campo v-slot="{ campo }" nome="cidade" rotulo="Cidade" class="sm:col-span-3">
            <Input v-bind="campo" />
          </Campo>
          <Campo v-slot="{ campo }" nome="uf" rotulo="UF" class="sm:col-span-1">
            <NativeSelect v-bind="campo" class="w-full">
              <NativeSelectOption v-for="uf in UFS" :key="uf" :value="uf">
                {{ uf }}
              </NativeSelectOption>
            </NativeSelect>
          </Campo>
          <Campo v-slot="{ campo }" nome="cep" rotulo="CEP" opcional class="sm:col-span-2">
            <Input v-bind="campo" inputmode="numeric" placeholder="00000-000" />
          </Campo>
          <Campo v-slot="{ campo }" nome="condominioId" rotulo="Condomínio" opcional class="sm:col-span-6" ajuda="O lazer e as comodidades do condomínio aparecem no anúncio.">
            <NativeSelect v-bind="campo" class="w-full">
              <NativeSelectOption value="">
                Nenhum
              </NativeSelectOption>
              <NativeSelectOption v-for="c in condominios" :key="c.id" :value="String(c.id)">
                {{ c.nome }}
              </NativeSelectOption>
            </NativeSelect>
          </Campo>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Redes sociais</CardTitle>
          <CardDescription>
            Os canais marcados são publicados junto com o anúncio e acompanham as edições. Desmarcar remove o post.
          </CardDescription>
        </CardHeader>
        <CardContent class="space-y-4">
          <div v-for="o in opcoesDeCanal" :key="o.canal" class="flex items-start gap-3">
            <Checkbox :id="`canal-${o.canal}`" class="mt-0.5" :model-value="o.marcado" :disabled="o.bloqueado" @update:model-value="alternarCanal(o.canal, $event === true)" />
            <div>
              <label :for="`canal-${o.canal}`" class="text-sm font-medium">{{ o.rotulo }}</label>
              <p class="text-muted-foreground text-sm">
                {{ o.aviso }}
                <RouterLink v-if="!o.conta" to="/painel/integracoes" class="text-primary hover:underline">
                  Conectar
                </RouterLink>
              </p>
            </div>
          </div>
          <FieldError v-if="erroCanais">
            {{ erroCanais }}
          </FieldError>

          <ul v-if="vinculadas.length" class="space-y-2 border-t pt-4" aria-label="Situação nas redes">
            <li v-for="p in vinculadas" :key="p.id" class="text-sm">
              <div class="flex flex-wrap items-center gap-2">
                <SituacaoCanal :publicacao="p" />
                <a v-if="p.link" :href="p.link" target="_blank" rel="noopener" class="text-primary inline-flex items-center gap-1 hover:underline">Ver post <ExternalLink class="size-3.5" /></a>
                <Button v-if="p.situacao === 'ERRO'" type="button" size="sm" variant="outline" @click="tentar(p.canal)">
                  <RotateCw /> Tentar novamente
                </Button>
              </div>
              <p v-if="p.erro" class="text-destructive mt-1">
                {{ p.erro }}
              </p>
            </li>
          </ul>
        </CardContent>
      </Card>

      <div class="bg-background/90 sticky bottom-0 -mx-4 flex items-center justify-between gap-3 border-t px-4 py-3 backdrop-blur md:-mx-8 md:px-8">
        <Button v-if="id" type="button" variant="destructive" @click="confirmarExclusao = true">
          <Trash2 /> Excluir
        </Button>
        <Button type="submit" size="lg" class="ml-auto" :disabled="isSubmitting || (!!id && !meta.dirty)">
          {{ id ? 'Salvar alterações' : 'Salvar e adicionar fotos' }}
        </Button>
      </div>
    </form>
  </div>

  <Confirmar
    v-model:aberto="confirmarExclusao" titulo="Excluir este anúncio?"
    descricao="O anúncio e as fotos são apagados, e os posts são removidos das redes. Não dá para desfazer."
    acao="Excluir" @confirmar="excluir"
  />
  <Confirmar
    v-model:aberto="confirmarDespublicar" titulo="Despublicar este anúncio?"
    descricao="Ele sai da vitrine e os posts são removidos das redes, com curtidas e comentários. Se o imóvel foi vendido ou alugado, prefira desligar “Disponível”."
    acao="Despublicar" @confirmar="despublicar"
  />
</template>
