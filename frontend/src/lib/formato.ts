import type { Finalidade } from './tipos'

export const TIPOS_IMOVEL: Record<string, string> = {
  APARTAMENTO: 'Apartamento',
  CASA: 'Casa',
  CASA_CONDOMINIO: 'Casa em condomínio',
  CHACARA: 'Chácara',
  COBERTURA: 'Cobertura',
  FAZENDA: 'Fazenda',
  GALPAO: 'Galpão',
  KITNET: 'Kitnet',
  LOFT: 'Loft',
  LOJA: 'Loja',
  PREDIO: 'Prédio',
  SALA_COMERCIAL: 'Sala comercial',
  SOBRADO: 'Sobrado',
  STUDIO: 'Studio',
  TERRENO: 'Terreno',
}

export const UFS = ['AC', 'AL', 'AM', 'AP', 'BA', 'CE', 'DF', 'ES', 'GO', 'MA', 'MG', 'MS', 'MT', 'PA', 'PB', 'PE', 'PI', 'PR', 'RJ', 'RN', 'RO', 'RR', 'RS', 'SC', 'SE', 'SP', 'TO']

const formatador = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })

export function moeda(valor: number): string {
  return formatador.format(valor)
}

export function preco(imovel: { valor: number | null, finalidade: Finalidade }): string {
  if (imovel.valor === null)
    return 'Valor sob consulta'
  return moeda(imovel.valor) + (imovel.finalidade === 'ALUGUEL' ? '/mês' : '')
}

export function rotuloEncerrado(finalidade: Finalidade): string {
  return finalidade === 'VENDA' ? 'Vendido' : 'Alugado'
}

export function plural(quantidade: number, nome: string): string {
  return `${quantidade} ${nome}${quantidade === 1 ? '' : 's'}`
}

/** Números brasileiros têm DDD + 8 ou 9 dígitos; o wa.me exige o código do país. */
export function linkWhatsapp(numero: string, texto: string): string {
  const completo = numero.length <= 11 ? `55${numero}` : numero
  return `https://wa.me/${completo}?text=${encodeURIComponent(texto)}`
}

/** Interpreta os dígitos como centavos, à maneira dos aplicativos de banco. */
export function centavosParaValor(texto: string): number | null {
  const digitos = texto.replace(/\D/g, '').slice(0, 15)
  return digitos ? Number(digitos) / 100 : null
}

export function valorParaTexto(valor: number | null): string {
  return valor === null ? '' : valor.toLocaleString('pt-BR', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}
