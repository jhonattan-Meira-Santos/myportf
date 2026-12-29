package br.com.myportf.integracao.meta;

import br.com.myportf.config.AppProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/meta")
class AdminMetaController {

	record MetaRequest(@NotNull(message = "Informe o ID do app") @Pattern(regexp = "\\d{5,30}", message = "O ID do app tem só números") String appId,
			@Size(max = 100, message = "Chave muito longa") String appSecret,
			@Pattern(regexp = "^$|\\d{5,30}", message = "O ID da configuração tem só números") String configId) {
	}

	record MetaDto(boolean configurado, String appId, String configId, String urlRetorno) {
	}

	private final ConfiguracaoMetaService configuracao;

	private final AppProperties props;

	AdminMetaController(ConfiguracaoMetaService configuracao, AppProperties props) {
		this.configuracao = configuracao;
		this.props = props;
	}

	@GetMapping
	MetaDto ver() {
		String retorno = ConexaoMetaService.urlRetorno(props);
		return configuracao.app()
			.map(a -> new MetaDto(true, a.id(), a.configId(), retorno))
			.orElseGet(() -> new MetaDto(false, null, null, retorno));
	}

	@PutMapping
	MetaDto salvar(@Valid @RequestBody MetaRequest dados) {
		configuracao.salvar(dados.appId(), dados.appSecret(), dados.configId());
		return ver();
	}

}
