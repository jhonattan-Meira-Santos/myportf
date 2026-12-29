import type { Foto } from './tipos'
import { describe, expect, it, vi } from 'vitest'
import { anuncioSchema, paraApi, valoresIniciais } from './anuncioForm'
import { ErroApi } from './api'
import { criarFila } from './filaDeFotos'
import { centavosParaValor, linkWhatsapp, preco, valorParaTexto } from './formato'

const valido = {
  ...valoresIniciais(),
  titulo: 'Casa',
  descricao: 'Boa',
  tipoImovel: 'CASA',
  logradouro: 'Rua A',
  bairro: 'Centro',
  cidade: 'Campinas',
  uf: 'SP',
}

describe('formulário de anúncio', () => {
  it('aceita sem valor, condomínio e IPTU', () => {
    const dados = anuncioSchema.parse(valido)
    expect(paraApi(dados)).toMatchObject({ valor: null, valorIptu: null, iptuPeriodicidade: null, condominioId: null })
  })

  it('envia a periodicidade só quando há IPTU', () => {
    expect(paraApi(anuncioSchema.parse({ ...valido, valorIptu: 100 })).iptuPeriodicidade).toBe('ANUAL')
  })

  it('exige valor para o WhatsApp', () => {
    expect(anuncioSchema.safeParse({ ...valido, canais: ['WHATSAPP'] }).error?.issues[0]?.path).toEqual(['canais'])
    expect(anuncioSchema.safeParse({ ...valido, canais: ['WHATSAPP'], valor: 10 }).success).toBe(true)
  })

  it('converte quantidades digitadas e recusa inválidas', () => {
    expect(anuncioSchema.parse({ ...valido, quartos: '3' }).quartos).toBe(3)
    expect(anuncioSchema.safeParse({ ...valido, quartos: '-1' }).success).toBe(false)
    expect(anuncioSchema.safeParse({ ...valido, quartos: '1.5' }).success).toBe(false)
  })
})

describe('formato', () => {
  it('lê os dígitos como centavos', () => {
    expect(centavosParaValor('R$ 1.234,56')).toBe(1234.56)
    expect(centavosParaValor('')).toBeNull()
    expect(valorParaTexto(350000)).toBe('350.000,00')
  })

  it('mostra o preço conforme a finalidade', () => {
    expect(preco({ valor: null, finalidade: 'VENDA' })).toBe('Valor sob consulta')
    expect(preco({ valor: 2000, finalidade: 'ALUGUEL' })).toMatch(/2\.000,00\/mês$/)
  })

  it('acrescenta o código do país só quando falta', () => {
    expect(linkWhatsapp('11999998888', 'oi')).toContain('wa.me/5511999998888')
    expect(linkWhatsapp('351912345678', 'oi')).toContain('wa.me/351912345678')
  })
})

describe('fila de fotos', () => {
  const arquivo = (nome: string) => new File(['x'], nome)
  const foto = (id: number): Foto => ({ id, url: '', miniatura: '', largura: 1, altura: 1 })

  it('envia no máximo 3 por vez e entrega na ordem escolhida', async () => {
    let ativos = 0
    let pico = 0
    const aoTerminar = vi.fn()
    const fila = criarFila(async (a) => {
      pico = Math.max(pico, ++ativos)
      const n = Number(a.name)
      await new Promise(r => setTimeout(r, (8 - n) * 3))
      ativos--
      return foto(n)
    }, aoTerminar)
    fila.adicionar([1, 2, 3, 4, 5, 6, 7].map(n => arquivo(String(n))))
    await vi.waitFor(() => expect(aoTerminar).toHaveBeenCalled())
    expect(pico).toBe(3)
    expect(aoTerminar.mock.calls[0]![0].map((f: Foto) => f.id)).toEqual([1, 2, 3, 4, 5, 6, 7])
    expect(fila.itens).toHaveLength(0)
  })

  it('mantém a foto com erro para repetir sem perder as outras', async () => {
    let falhar = true
    const aoTerminar = vi.fn()
    const fila = criarFila(async (a) => {
      if (a.name === '2' && falhar)
        throw new ErroApi(422, 'Formato não aceito')
      return foto(Number(a.name))
    }, aoTerminar)
    fila.adicionar([arquivo('1'), arquivo('2')])
    await vi.waitFor(() => expect(aoTerminar).toHaveBeenCalledTimes(1))
    expect(fila.itens.map(i => i.erro)).toEqual(['Formato não aceito'])
    falhar = false
    fila.repetir(fila.itens[0]!)
    await vi.waitFor(() => expect(aoTerminar).toHaveBeenCalledTimes(2))
    expect(fila.itens).toHaveLength(0)
  })
})
