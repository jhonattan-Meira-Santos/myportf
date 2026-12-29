package br.com.myportf.integracao.meta;

import br.com.myportf.config.AppProperties;
import br.com.myportf.config.RegraException;
import br.com.myportf.integracao.PublicacaoDto;
import br.com.myportf.integracao.PublicacaoService;
import br.com.myportf.seguranca.UsuarioLogado;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/painel/integracoes")
class IntegracaoController {

	private static final Logger log = LoggerFactory.getLogger(IntegracaoController.class);

	private static final String STATE = "meta_state";

	private static final Duration AVISO_DE_VALIDADE = Duration.ofDays(7);

	record Situacao(boolean disponivel, boolean conectado, boolean reconectar, boolean expiraEmBreve,
			Instant tokenExpiraEm, String paginaId, String paginaNome, String instagramUsuario, String catalogoId,
			String catalogoNome, List<PublicacaoDto> remocoesPendentes) {
	}

	record Url(String url) {
	}

	record Selecao(@NotBlank(message = "Escolha uma Página") String paginaId, String catalogoId) {
	}

	private final ConexaoMetaService servico;

	private final ConexaoMetaRepository conexoes;

	private final PublicacaoService publicacoes;

	private final AppProperties props;

	private final Clock relogio;

	IntegracaoController(ConexaoMetaService servico, ConexaoMetaRepository conexoes, PublicacaoService publicacoes,
			AppProperties props, Clock relogio) {
		this.servico = servico;
		this.conexoes = conexoes;
		this.publicacoes = publicacoes;
		this.props = props;
		this.relogio = relogio;
	}

	@GetMapping
	Situacao ver(@AuthenticationPrincipal UsuarioLogado logado) {
		ConexaoMeta c = conexoes.findById(logado.corretorId()).orElse(null);
		boolean disponivel = servico.disponivel();
		var remocoes = publicacoes.remocoesPendentes(logado.corretorId());
		if (c == null) {
			return new Situacao(disponivel, false, false, false, null, null, null, null, null, null, remocoes);
		}
		Instant expira = c.getTokenExpiraEm();
		boolean emBreve = expira != null && expira.isBefore(relogio.instant().plus(AVISO_DE_VALIDADE));
		return new Situacao(disponivel, true, c.isReconectar(), emBreve, expira, c.getPaginaId(), c.getPaginaNome(),
				c.getInstagramUsuario(), c.getCatalogoId(), c.getCatalogoNome(), remocoes);
	}

	@PostMapping("/meta/iniciar")
	Url iniciar(HttpSession sessao) {
		String state = UUID.randomUUID().toString();
		String url = servico.urlAutorizacao(state);
		sessao.setAttribute(STATE, state);
		return new Url(url);
	}

	/** A Meta devolve o navegador aqui. O state só vale uma vez e pertence a esta sessão. */
	@GetMapping("/meta/retorno")
	void retorno(@AuthenticationPrincipal UsuarioLogado logado, @RequestParam(required = false) String code,
			@RequestParam(required = false) String state, HttpSession sessao, HttpServletResponse resposta)
			throws IOException {
		Object esperado = sessao.getAttribute(STATE);
		sessao.removeAttribute(STATE);
		String resultado;
		if (esperado == null || !esperado.equals(state)) {
			resultado = "invalido";
		}
		else if (code == null) {
			resultado = "cancelado";
		}
		else {
			try {
				servico.concluirAutorizacao(logado.corretorId(), code);
				publicacoes.retomarAposConexao(logado.corretorId());
				resultado = "ok";
			}
			catch (MetaException | RegraException e) {
				log.warn("Falha ao concluir autorização da Meta: {}", e.getMessage());
				resultado = "falha";
			}
		}
		resposta.sendRedirect(props.urlPainel() + "/painel/integracoes?resultado=" + resultado);
	}

	@GetMapping("/meta/opcoes")
	ConexaoMetaService.Opcoes opcoes(@AuthenticationPrincipal UsuarioLogado logado) {
		return servico.opcoes(logado.corretorId());
	}

	@PutMapping("/meta/selecao")
	Situacao selecionar(@AuthenticationPrincipal UsuarioLogado logado, @Valid @RequestBody Selecao dados) {
		servico.selecionar(logado.corretorId(), dados.paginaId(), dados.catalogoId());
		publicacoes.retomarAposConexao(logado.corretorId());
		return ver(logado);
	}

	@DeleteMapping("/meta")
	Situacao desconectar(@AuthenticationPrincipal UsuarioLogado logado) {
		servico.desconectar(logado.corretorId());
		return ver(logado);
	}

	@PostMapping("/remocoes/{id}/tentar")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void tentarRemocao(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id) {
		publicacoes.tentarRemocao(logado.corretorId(), id);
	}

	@DeleteMapping("/remocoes/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void descartarRemocao(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id) {
		publicacoes.descartarRemocao(logado.corretorId(), id);
	}

	@ExceptionHandler
	ProblemDetail erroDaMeta(MetaException e) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, e.getMessage());
	}

}
