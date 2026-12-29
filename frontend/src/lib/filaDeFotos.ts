import type { Foto } from './tipos'
import { reactive } from 'vue'
import { mensagemDe } from './api'

export interface EnvioDeFoto {
  chave: number
  arquivo: File
  progresso: number
  situacao: 'aguardando' | 'enviando' | 'pronta' | 'erro'
  erro: string
  foto: Foto | null
}

type Enviar = (arquivo: File, aoProgredir: (porcento: number) => void) => Promise<Foto>

const SIMULTANEOS = 3
let sequencia = 0

/** Envia várias fotos, poucas por vez. O erro de uma não interrompe as demais. */
export function criarFila(enviar: Enviar, aoTerminar: (prontas: Foto[]) => void | Promise<void>) {
  const itens = reactive<EnvioDeFoto[]>([])
  let ativos = 0

  function adicionar(arquivos: File[]) {
    for (const arquivo of arquivos)
      itens.push({ chave: ++sequencia, arquivo, progresso: 0, situacao: 'aguardando', erro: '', foto: null })
    avancar()
  }

  function repetir(item: EnvioDeFoto) {
    item.situacao = 'aguardando'
    item.erro = ''
    item.progresso = 0
    avancar()
  }

  function descartar(item: EnvioDeFoto) {
    itens.splice(itens.indexOf(item), 1)
  }

  function avancar() {
    while (ativos < SIMULTANEOS) {
      const proximo = itens.find(i => i.situacao === 'aguardando')
      if (!proximo)
        break
      void processar(proximo)
    }
    if (ativos === 0)
      encerrar()
  }

  async function processar(item: EnvioDeFoto) {
    ativos++
    item.situacao = 'enviando'
    try {
      item.foto = await enviar(item.arquivo, p => item.progresso = p)
      item.situacao = 'pronta'
    }
    catch (e) {
      item.erro = mensagemDe(e)
      item.situacao = 'erro'
    }
    ativos--
    avancar()
  }

  /** Entrega as fotos na ordem em que foram escolhidas, e não na que terminaram. */
  function encerrar() {
    const prontas = itens.filter(i => i.situacao === 'pronta')
    if (!prontas.length)
      return
    prontas.forEach(descartar)
    void aoTerminar(prontas.map(i => i.foto!))
  }

  return { itens, adicionar, repetir, descartar }
}
