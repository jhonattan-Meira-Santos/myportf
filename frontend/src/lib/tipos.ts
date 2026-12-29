export type Canal = 'INSTAGRAM' | 'FACEBOOK' | 'WHATSAPP'
export type Finalidade = 'VENDA' | 'ALUGUEL'
export type Periodicidade = 'MENSAL' | 'ANUAL'
export type SituacaoPublicacao = 'AGUARDANDO' | 'PENDENTE' | 'PUBLICADO' | 'ERRO' | 'RECONECTAR' | 'DESVINCULADO'

export interface Contexto {
  tipo: 'PAINEL' | 'VITRINE' | 'RAIZ'
  slug: string | null
  urlPainel: string
  modeloUrlVitrine: string
  maxFotos: number
}

export interface Pagina<T> {
  itens: T[]
  pagina: number
  totalPaginas: number
  total: number
}

export interface Foto {
  id: number
  url: string
  miniatura: string
  largura: number
  altura: number
}

export interface Publicacao {
  id: number
  canal: Canal
  canalRotulo: string
  vinculado: boolean
  situacao: SituacaoPublicacao
  titulo: string
  link: string | null
  erro: string | null
  sincronizadoEm: string | null
}

export interface Resumo {
  id: number
  titulo: string
  finalidade: Finalidade
  tipoImovel: string
  tipoRotulo: string
  valor: number | null
  bairro: string
  cidade: string
  uf: string
  quartos: number
  banheiros: number
  vagas: number
  disponivel: boolean
  status: 'RASCUNHO' | 'PUBLICADO'
  capa: string | null
}

export interface ItemPainel {
  anuncio: Resumo
  publicacoes: Publicacao[]
}

export interface Anuncio extends Omit<Resumo, 'capa' | 'tipoRotulo'> {
  descricao: string
  valorCondominio: number | null
  valorIptu: number | null
  iptuPeriodicidade: Periodicidade | null
  cep: string | null
  logradouro: string
  numero: string | null
  complemento: string | null
  condominioId: number | null
  urlPublica: string
  fotos: Foto[]
  publicacoes: Publicacao[]
}

export interface Comodidade {
  id: number
  nome: string
}

export interface Condominio {
  id: number
  nome: string
  descricao: string | null
  cep: string | null
  logradouro: string | null
  numero: string | null
  bairro: string | null
  cidade: string | null
  uf: string | null
  comodidades: Comodidade[]
}

export interface Integracao {
  disponivel: boolean
  conectado: boolean
  reconectar: boolean
  expiraEmBreve: boolean
  tokenExpiraEm: string | null
  paginaId: string | null
  paginaNome: string | null
  instagramUsuario: string | null
  catalogoId: string | null
  catalogoNome: string | null
  remocoesPendentes: Publicacao[]
}

export interface Perfil {
  nomeExibicao: string
  creci: string | null
  whatsapp: string | null
  bio: string | null
  foto: string | null
  slug: string
  urlVitrine: string
}

export interface CorretorAdmin {
  id: number
  nome: string
  email: string
  slug: string
  creci: string | null
  urlVitrine: string
  ativo: boolean
  acessoAtivado: boolean
}

export interface Vitrine {
  nome: string
  creci: string | null
  whatsapp: string | null
  bio: string | null
  foto: string | null
  cidades: string[]
  tipos: { valor: string, rotulo: string }[]
}

export interface Imovel {
  resumo: Resumo
  descricao: string
  valorCondominio: number | null
  valorIptu: number | null
  iptuPeriodicidade: Periodicidade | null
  cep: string | null
  logradouro: string
  numero: string | null
  complemento: string | null
  condominio: { nome: string, descricao: string | null, comodidades: string[] } | null
  fotos: Foto[]
}
