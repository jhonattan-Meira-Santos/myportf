<script setup lang="ts">
import { esquema } from '@/lib/esquema'
import type { Comodidade, Condominio } from '@/lib/tipos'
import { Pencil, Plus, Trash2 } from '@lucide/vue'
import { useField, useForm } from 'vee-validate'
import { computed, ref } from 'vue'
import { toast } from 'vue-sonner'
import { z } from 'zod'
import Cabecalho from '@/components/Cabecalho.vue'
import Campo from '@/components/Campo.vue'
import Confirmar from '@/components/Confirmar.vue'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Checkbox } from '@/components/ui/checkbox'
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { Textarea } from '@/components/ui/textarea'
import { api, ErroApi, mensagemDe } from '@/lib/api'
import { UFS } from '@/lib/formato'

const condominios = ref<Condominio[] | null>(null)
const comodidades = ref<Comodidade[]>([])
const aberto = ref(false)
const editando = ref<number | null>(null)
const excluindo = ref<Condominio | null>(null)
const confirmando = computed({ get: () => excluindo.value !== null, set: v => !v && (excluindo.value = null) })
const novaComodidade = ref('')

const texto = (max: number) => z.string().trim().max(max, `Máximo de ${max} caracteres`)
const { handleSubmit, isSubmitting, setErrors, resetForm } = useForm({
  validationSchema: esquema(z.object({
    nome: texto(120).min(1, 'Informe o nome'),
    descricao: texto(2000),
    logradouro: texto(160),
    numero: texto(20),
    bairro: texto(100),
    cidade: texto(100),
    uf: z.string(),
    cep: z.string().regex(/^$|^\d{5}-?\d{3}$/, 'CEP inválido'),
    comodidades: z.array(z.number()),
  })),
  initialValues: iniciais(),
})
const { value: escolhidas } = useField<number[]>('comodidades')

function iniciais(c?: Condominio) {
  return {
    nome: c?.nome ?? '',
    descricao: c?.descricao ?? '',
    logradouro: c?.logradouro ?? '',
    numero: c?.numero ?? '',
    bairro: c?.bairro ?? '',
    cidade: c?.cidade ?? '',
    uf: c?.uf ?? '',
    cep: c?.cep ?? '',
    comodidades: c?.comodidades.map(x => x.id) ?? [],
  }
}

async function carregar() {
  try {
    [condominios.value, comodidades.value] = await Promise.all([
      api.get<Condominio[]>('/api/painel/condominios'),
      api.get<Comodidade[]>('/api/painel/comodidades'),
    ])
  }
  catch (e) {
    toast.error(mensagemDe(e))
  }
}
void carregar()

function abrir(c?: Condominio) {
  editando.value = c?.id ?? null
  resetForm({ values: iniciais(c) })
  novaComodidade.value = ''
  aberto.value = true
}

function alternar(id: number, ligar: boolean) {
  escolhidas.value = ligar ? [...escolhidas.value, id] : escolhidas.value.filter(x => x !== id)
}

async function adicionarComodidade() {
  const nome = novaComodidade.value.trim()
  if (!nome)
    return
  try {
    const criada = await api.post<Comodidade>('/api/painel/comodidades', { nome })
    if (!comodidades.value.some(c => c.id === criada.id))
      comodidades.value = [...comodidades.value, criada].sort((a, b) => a.nome.localeCompare(b.nome, 'pt-BR'))
    if (!escolhidas.value.includes(criada.id))
      alternar(criada.id, true)
    novaComodidade.value = ''
  }
  catch (e) {
    toast.error(mensagemDe(e))
  }
}

const salvar = handleSubmit(async (dados) => {
  try {
    if (editando.value)
      await api.put(`/api/painel/condominios/${editando.value}`, dados)
    else
      await api.post('/api/painel/condominios', dados)
    aberto.value = false
    toast.success('Condomínio salvo')
    await carregar()
  }
  catch (e) {
    if (e instanceof ErroApi)
      setErrors(e.campos)
    toast.error(mensagemDe(e))
  }
})

async function excluir(c: Condominio) {
  try {
    await api.delete(`/api/painel/condominios/${c.id}`)
    toast.success('Condomínio excluído')
    await carregar()
  }
  catch (e) {
    toast.error(mensagemDe(e))
  }
}
</script>

<template>
  <Cabecalho titulo="Condomínios" descricao="Cadastre uma vez e vincule a vários anúncios.">
    <Button @click="abrir()">
      <Plus /> Novo condomínio
    </Button>
  </Cabecalho>

  <p v-if="condominios?.length === 0" class="text-muted-foreground rounded-xl border border-dashed p-10 text-center text-sm">
    Nenhum condomínio cadastrado.
  </p>
  <div class="space-y-3">
    <Card v-for="c in condominios" :key="c.id">
      <CardContent class="flex items-start justify-between gap-4">
        <div>
          <h2 class="font-medium">
            {{ c.nome }}
          </h2>
          <p v-if="c.cidade" class="text-muted-foreground text-sm">
            {{ [c.bairro, c.cidade].filter(Boolean).join(', ') }}{{ c.uf ? `/${c.uf}` : '' }}
          </p>
          <div class="mt-2 flex flex-wrap gap-1.5">
            <Badge v-for="x in c.comodidades" :key="x.id" variant="secondary">
              {{ x.nome }}
            </Badge>
          </div>
        </div>
        <div class="flex">
          <Button variant="ghost" size="icon" :aria-label="`Editar ${c.nome}`" @click="abrir(c)">
            <Pencil />
          </Button>
          <Button variant="ghost" size="icon" :aria-label="`Excluir ${c.nome}`" @click="excluindo = c">
            <Trash2 />
          </Button>
        </div>
      </CardContent>
    </Card>
  </div>

  <Dialog v-model:open="aberto">
    <DialogContent class="max-h-[90vh] overflow-y-auto sm:max-w-2xl">
      <DialogHeader>
        <DialogTitle>{{ editando ? 'Editar condomínio' : 'Novo condomínio' }}</DialogTitle>
      </DialogHeader>
      <form class="grid gap-4 sm:grid-cols-6" novalidate @submit="salvar">
        <Campo v-slot="{ campo }" nome="nome" rotulo="Nome" class="sm:col-span-6">
          <Input v-bind="campo" />
        </Campo>
        <Campo v-slot="{ campo }" nome="descricao" rotulo="Descrição" opcional class="sm:col-span-6">
          <Textarea v-bind="campo" rows="3" />
        </Campo>
        <fieldset class="sm:col-span-6">
          <legend class="mb-2 text-sm font-medium">
            Lazer e comodidades
          </legend>
          <div class="grid grid-cols-2 gap-2 sm:grid-cols-3">
            <label v-for="x in comodidades" :key="x.id" class="flex items-center gap-2 text-sm">
              <Checkbox :model-value="escolhidas.includes(x.id)" @update:model-value="alternar(x.id, $event === true)" />
              {{ x.nome }}
            </label>
          </div>
          <div class="mt-3 flex max-w-sm gap-2">
            <Input v-model="novaComodidade" maxlength="60" placeholder="Outra comodidade" aria-label="Outra comodidade" @keydown.enter.prevent="adicionarComodidade" />
            <Button type="button" variant="outline" @click="adicionarComodidade">
              Adicionar
            </Button>
          </div>
        </fieldset>
        <Campo v-slot="{ campo }" nome="logradouro" rotulo="Logradouro" opcional class="sm:col-span-4">
          <Input v-bind="campo" />
        </Campo>
        <Campo v-slot="{ campo }" nome="numero" rotulo="Número" opcional class="sm:col-span-2">
          <Input v-bind="campo" />
        </Campo>
        <Campo v-slot="{ campo }" nome="bairro" rotulo="Bairro" opcional class="sm:col-span-3">
          <Input v-bind="campo" />
        </Campo>
        <Campo v-slot="{ campo }" nome="cidade" rotulo="Cidade" opcional class="sm:col-span-3">
          <Input v-bind="campo" />
        </Campo>
        <Campo v-slot="{ campo }" nome="uf" rotulo="UF" opcional class="sm:col-span-3">
          <NativeSelect v-bind="campo" class="w-full">
            <NativeSelectOption value="" />
            <NativeSelectOption v-for="uf in UFS" :key="uf" :value="uf">
              {{ uf }}
            </NativeSelectOption>
          </NativeSelect>
        </Campo>
        <Campo v-slot="{ campo }" nome="cep" rotulo="CEP" opcional class="sm:col-span-3">
          <Input v-bind="campo" inputmode="numeric" />
        </Campo>
        <DialogFooter class="sm:col-span-6">
          <Button type="submit" :disabled="isSubmitting">
            Salvar condomínio
          </Button>
        </DialogFooter>
      </form>
    </DialogContent>
  </Dialog>

  <Confirmar
    v-model:aberto="confirmando" :titulo="`Excluir ${excluindo?.nome}?`" descricao="Só é possível excluir condomínios sem anúncios vinculados."
    acao="Excluir" @confirmar="excluindo && excluir(excluindo)"
  />
</template>
