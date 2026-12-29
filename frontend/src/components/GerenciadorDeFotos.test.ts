import type { Foto } from '@/lib/tipos'
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, expect, it, vi } from 'vitest'
import { defineComponent, ref } from 'vue'
import { api, enviarArquivo } from '@/lib/api'
import { useContexto } from '@/stores/contexto'
import GerenciadorDeFotos from './GerenciadorDeFotos.vue'

vi.mock('@/lib/api', async original => ({
  ...await original<typeof import('@/lib/api')>(),
  api: { put: vi.fn(), delete: vi.fn() },
  enviarArquivo: vi.fn(),
}))

const foto = (id: number): Foto => ({ id, url: `/${id}`, miniatura: `/${id}-mini`, largura: 1, altura: 1 })

function montar(iniciais: Foto[]) {
  const fotos = ref(iniciais)
  const tela = mount(defineComponent({
    components: { GerenciadorDeFotos },
    setup: () => ({ fotos }),
    template: '<GerenciadorDeFotos v-model="fotos" :anuncio-id="7" />',
  }))
  return { fotos, tela }
}

async function escolher(tela: ReturnType<typeof montar>['tela'], nomes: string[]) {
  const campo = tela.find('input[type=file]')
  Object.defineProperty(campo.element, 'files', { value: nomes.map(n => new File(['x'], n)), configurable: true })
  await campo.trigger('change')
  await flushPromises()
}

beforeEach(() => {
  setActivePinia(createPinia())
  useContexto().maxFotos = 4
  vi.mocked(enviarArquivo).mockReset().mockImplementation(async (_url, arquivo) => foto(Number(arquivo.name)))
  vi.mocked(api.put).mockReset().mockResolvedValue(undefined)
})

it('mostra as fotos enviadas e grava a ordem com todas elas', async () => {
  const { fotos, tela } = montar([foto(1)])
  await escolher(tela, ['2', '3'])
  expect(api.put).toHaveBeenCalledExactlyOnceWith('/api/painel/anuncios/7/fotos/ordem', [1, 2, 3])
  expect(fotos.value.map(f => f.id)).toEqual([1, 2, 3])
})

it('não perde as fotos se a ordem não puder ser gravada', async () => {
  vi.mocked(api.put).mockRejectedValue(new Error('falhou'))
  const { fotos, tela } = montar([])
  await escolher(tela, ['1', '2'])
  expect(fotos.value.map(f => f.id)).toEqual([1, 2])
})

it('envia só o que cabe no limite', async () => {
  const { fotos, tela } = montar([foto(1), foto(2), foto(3)])
  await escolher(tela, ['4', '5'])
  expect(enviarArquivo).toHaveBeenCalledTimes(1)
  expect(fotos.value).toHaveLength(4)
})
