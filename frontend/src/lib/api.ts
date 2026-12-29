/** Erro já com mensagem pronta para exibir; `campos` traz os erros de validação por campo. */
export class ErroApi extends Error {
  status: number
  campos: Record<string, string>

  constructor(status: number, mensagem: string, campos: Record<string, string> = {}) {
    super(mensagem)
    this.status = status
    this.campos = campos
  }
}

const MENSAGEM_PADRAO = 'Não foi possível concluir. Tente novamente.'

function tokenCsrf(): string {
  const cookie = document.cookie.split('; ').find(c => c.startsWith('XSRF-TOKEN='))
  return cookie ? decodeURIComponent(cookie.slice('XSRF-TOKEN='.length)) : ''
}

let aoPerderSessao: () => void = () => {}

export function definirAoPerderSessao(acao: () => void) {
  aoPerderSessao = acao
}

function erroDaResposta(status: number, texto: string): ErroApi {
  let corpo: { detail?: string, campos?: Record<string, string> } = {}
  try {
    corpo = JSON.parse(texto)
  }
  catch {
    // Resposta sem JSON, como a de um proxy
  }
  if (status === 401 && !corpo.detail) {
    aoPerderSessao()
    return new ErroApi(status, 'Sua sessão terminou. Entre novamente.')
  }
  return new ErroApi(status, corpo.detail ?? MENSAGEM_PADRAO, corpo.campos)
}

async function chamar<T>(metodo: string, url: string, corpo?: unknown): Promise<T> {
  const cabecalhos: Record<string, string> = { Accept: 'application/json' }
  if (metodo !== 'GET')
    cabecalhos['X-XSRF-TOKEN'] = tokenCsrf()
  if (corpo !== undefined)
    cabecalhos['Content-Type'] = 'application/json'
  let resposta: Response
  try {
    resposta = await fetch(url, {
      method: metodo,
      headers: cabecalhos,
      body: corpo === undefined ? undefined : JSON.stringify(corpo),
    })
  }
  catch {
    throw new ErroApi(0, 'Sem conexão com o servidor.')
  }
  const texto = await resposta.text()
  if (!resposta.ok)
    throw erroDaResposta(resposta.status, texto)
  return (texto ? JSON.parse(texto) : undefined) as T
}

export const api = {
  get: <T>(url: string) => chamar<T>('GET', url),
  post: <T>(url: string, corpo?: unknown) => chamar<T>('POST', url, corpo),
  put: <T>(url: string, corpo?: unknown) => chamar<T>('PUT', url, corpo),
  delete: <T>(url: string) => chamar<T>('DELETE', url),
}

/** Usa XMLHttpRequest porque o fetch não informa o progresso do envio. */
export function enviarArquivo<T>(url: string, arquivo: File, aoProgredir: (porcento: number) => void = () => {}): Promise<T> {
  return new Promise((resolver, rejeitar) => {
    const xhr = new XMLHttpRequest()
    xhr.open('POST', url)
    xhr.setRequestHeader('X-XSRF-TOKEN', tokenCsrf())
    xhr.setRequestHeader('Accept', 'application/json')
    xhr.upload.onprogress = e => e.lengthComputable && aoProgredir(Math.round((e.loaded / e.total) * 100))
    xhr.onerror = () => rejeitar(new ErroApi(0, 'Sem conexão com o servidor.'))
    xhr.onload = () => {
      if (xhr.status >= 200 && xhr.status < 300)
        resolver(JSON.parse(xhr.responseText) as T)
      else
        rejeitar(erroDaResposta(xhr.status, xhr.responseText))
    }
    const dados = new FormData()
    dados.append('arquivo', arquivo)
    xhr.send(dados)
  })
}

export function mensagemDe(erro: unknown): string {
  return erro instanceof ErroApi ? erro.message : MENSAGEM_PADRAO
}
