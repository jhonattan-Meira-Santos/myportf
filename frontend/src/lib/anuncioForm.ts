import type { Anuncio, Canal } from './tipos'
import { z } from 'zod'

const texto = (max: number) => z.string().trim().max(max, `Máximo de ${max} caracteres`)
const obrigatorio = (max: number, mensagem: string) => texto(max).min(1, mensagem)
const quantidade = z.coerce.number({ message: 'Informe um número' }).int('Use um número inteiro').min(0, 'Valor inválido').max(99, 'Máximo de 99')
const dinheiro = z.number().positive('O valor deve ser maior que zero').nullable()
const cep = z.string().regex(/^$|^\d{5}-?\d{3}$/, 'CEP inválido')

export const anuncioSchema = z.object({
  titulo: obrigatorio(120, 'Informe o título'),
  descricao: obrigatorio(5000, 'Informe a descrição'),
  finalidade: z.enum(['VENDA', 'ALUGUEL']),
  tipoImovel: z.string().min(1, 'Escolha o tipo do imóvel'),
  valor: dinheiro,
  valorCondominio: dinheiro,
  valorIptu: dinheiro,
  iptuPeriodicidade: z.enum(['MENSAL', 'ANUAL']),
  cep,
  logradouro: obrigatorio(160, 'Informe o logradouro'),
  numero: texto(20),
  complemento: texto(80),
  bairro: obrigatorio(100, 'Informe o bairro'),
  cidade: obrigatorio(100, 'Informe a cidade'),
  uf: z.string().length(2, 'Informe a UF'),
  quartos: quantidade,
  banheiros: quantidade,
  vagas: quantidade,
  disponivel: z.boolean(),
  condominioId: z.string(),
  canais: z.array(z.enum(['INSTAGRAM', 'FACEBOOK', 'WHATSAPP'])),
}).superRefine((dados, contexto) => {
  if (dados.canais.includes('WHATSAPP') && dados.valor === null) {
    contexto.addIssue({ code: 'custom', path: ['canais'], message: 'O catálogo do WhatsApp exige um valor. Preencha o valor ou desmarque o canal.' })
  }
})

export type AnuncioForm = z.infer<typeof anuncioSchema>

export function valoresIniciais(anuncio?: Anuncio): AnuncioForm {
  return {
    titulo: anuncio?.titulo ?? '',
    descricao: anuncio?.descricao ?? '',
    finalidade: anuncio?.finalidade ?? 'VENDA',
    tipoImovel: anuncio?.tipoImovel ?? '',
    valor: anuncio?.valor ?? null,
    valorCondominio: anuncio?.valorCondominio ?? null,
    valorIptu: anuncio?.valorIptu ?? null,
    iptuPeriodicidade: anuncio?.iptuPeriodicidade ?? 'ANUAL',
    cep: anuncio?.cep ?? '',
    logradouro: anuncio?.logradouro ?? '',
    numero: anuncio?.numero ?? '',
    complemento: anuncio?.complemento ?? '',
    bairro: anuncio?.bairro ?? '',
    cidade: anuncio?.cidade ?? '',
    uf: anuncio?.uf ?? '',
    quartos: anuncio?.quartos ?? 0,
    banheiros: anuncio?.banheiros ?? 0,
    vagas: anuncio?.vagas ?? 0,
    disponivel: anuncio?.disponivel ?? true,
    condominioId: anuncio?.condominioId ? String(anuncio.condominioId) : '',
    canais: anuncio?.publicacoes.filter(p => p.vinculado).map(p => p.canal as Canal) ?? [],
  }
}

/** Converte o formulário para o formato da API. */
export function paraApi(dados: AnuncioForm) {
  return {
    ...dados,
    iptuPeriodicidade: dados.valorIptu === null ? null : dados.iptuPeriodicidade,
    condominioId: dados.condominioId ? Number(dados.condominioId) : null,
  }
}
