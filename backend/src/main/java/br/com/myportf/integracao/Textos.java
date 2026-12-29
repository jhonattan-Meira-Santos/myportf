package br.com.myportf.integracao;

import br.com.myportf.anuncio.Finalidade;
import br.com.myportf.anuncio.Periodicidade;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class Textos {

	private static final Locale BRASIL = Locale.of("pt", "BR");

	private Textos() {
	}

	/** Se passar do limite, só a descrição é cortada: valor e link sempre aparecem. */
	public static String legenda(Conteudo c, int limite) {
		List<String> topo = new ArrayList<>();
		if (!c.disponivel()) {
			topo.add("*** " + c.finalidade().encerrado() + " ***");
		}
		topo.add(c.titulo());
		topo.add("");
		topo.add(c.tipoImovel().rotulo() + " para " + (c.finalidade() == Finalidade.VENDA ? "venda" : "alugar") + " em "
				+ c.bairro() + ", " + c.cidade() + "/" + c.uf());
		topo.add("Valor: " + valor(c));
		if (c.valorCondominio() != null) {
			topo.add("Condomínio: " + moeda(c.valorCondominio()) + "/mês");
		}
		if (c.valorIptu() != null) {
			topo.add("IPTU: " + iptu(c));
		}
		String comodos = comodos(c);
		if (!comodos.isEmpty()) {
			topo.add(comodos);
		}
		if (c.condominio() != null) {
			topo.add(c.condominio() + (c.comodidades().isEmpty() ? "" : ": " + String.join(", ", c.comodidades())));
		}
		String inicio = String.join("\n", topo) + "\n\n";
		String fim = "\n\nFotos e detalhes: " + c.url();
		return inicio + cortar(c.descricao(), Math.max(0, limite - inicio.length() - fim.length())) + fim;
	}

	/** O que mudou para quem viu o post antigo. */
	public static List<String> mudancas(Conteudo antes, Conteudo depois) {
		List<String> m = new ArrayList<>();
		if (antes.disponivel() != depois.disponivel()) {
			m.add(depois.disponivel() ? "Imóvel disponível novamente" : "Imóvel " + depois.finalidade().encerrado());
		}
		if (antes.finalidade() != depois.finalidade()) {
			m.add("Agora para " + (depois.finalidade() == Finalidade.VENDA ? "venda" : "alugar"));
		}
		if (diferente(antes.valor(), depois.valor()) || antes.finalidade() != depois.finalidade()) {
			m.add("Valor: " + valor(depois));
		}
		if (diferente(antes.valorCondominio(), depois.valorCondominio())) {
			m.add("Condomínio: " + (depois.valorCondominio() == null ? "consulte" : moeda(depois.valorCondominio()) + "/mês"));
		}
		if (diferente(antes.valorIptu(), depois.valorIptu())
				|| antes.iptuPeriodicidade() != depois.iptuPeriodicidade()) {
			m.add("IPTU: " + (depois.valorIptu() == null ? "consulte" : iptu(depois)));
		}
		if (!antes.titulo().equals(depois.titulo())) {
			m.add("Título: " + depois.titulo());
		}
		if (antes.tipoImovel() != depois.tipoImovel()) {
			m.add("Tipo: " + depois.tipoImovel().rotulo());
		}
		if (!List.of(antes.bairro(), antes.cidade(), antes.uf())
			.equals(List.of(depois.bairro(), depois.cidade(), depois.uf()))) {
			m.add("Localização: " + depois.bairro() + ", " + depois.cidade() + "/" + depois.uf());
		}
		if (antes.quartos() != depois.quartos() || antes.banheiros() != depois.banheiros()
				|| antes.vagas() != depois.vagas()) {
			m.add(comodos(depois).isEmpty() ? "Cômodos atualizados" : comodos(depois));
		}
		if (!Objects.equals(antes.condominio(), depois.condominio())
				|| !antes.comodidades().equals(depois.comodidades())) {
			m.add("Informações do condomínio atualizadas");
		}
		if (!antes.descricao().equals(depois.descricao())) {
			m.add("Descrição atualizada");
		}
		if (!antes.fotos().equals(depois.fotos())) {
			m.add("Fotos atualizadas");
		}
		return m;
	}

	public static String moeda(BigDecimal valor) {
		return NumberFormat.getCurrencyInstance(BRASIL).format(valor);
	}

	public static String cortar(String texto, int limite) {
		if (texto.length() <= limite) {
			return texto;
		}
		return limite < 4 ? "" : texto.substring(0, limite - 3).stripTrailing() + "...";
	}

	/** Confere o endereço inteiro: /imovel/1 não pode casar com /imovel/12. */
	static boolean contemLink(String texto, String url) {
		int posicao = texto.indexOf(url);
		while (posicao >= 0) {
			int fim = posicao + url.length();
			if (fim == texto.length() || !Character.isDigit(texto.charAt(fim))) {
				return true;
			}
			posicao = texto.indexOf(url, fim);
		}
		return false;
	}

	public static boolean ehDoAnuncio(String texto, Conteudo conteudo) {
		return contemLink(texto, conteudo.url());
	}

	private static String valor(Conteudo c) {
		return c.valor() == null ? "sob consulta"
				: moeda(c.valor()) + (c.finalidade() == Finalidade.ALUGUEL ? "/mês" : "");
	}

	private static String iptu(Conteudo c) {
		return moeda(c.valorIptu()) + (c.iptuPeriodicidade() == Periodicidade.MENSAL ? "/mês" : "/ano");
	}

	private static String comodos(Conteudo c) {
		List<String> partes = new ArrayList<>();
		contar(partes, c.quartos(), "quarto");
		contar(partes, c.banheiros(), "banheiro");
		contar(partes, c.vagas(), "vaga");
		return String.join(" | ", partes);
	}

	private static void contar(List<String> partes, int quantidade, String nome) {
		if (quantidade > 0) {
			partes.add(quantidade + " " + nome + (quantidade > 1 ? "s" : ""));
		}
	}

	private static boolean diferente(BigDecimal a, BigDecimal b) {
		return a == null || b == null ? a != b : a.compareTo(b) != 0;
	}

}
