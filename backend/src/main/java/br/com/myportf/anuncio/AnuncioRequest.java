package br.com.myportf.anuncio;

import br.com.myportf.integracao.Canal;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.Set;

public record AnuncioRequest(
		@NotBlank(message = "Informe o título") @Size(max = 120, message = "Máximo de 120 caracteres") String titulo,
		@NotBlank(message = "Informe a descrição") @Size(max = 5000, message = "Máximo de 5000 caracteres") String descricao,
		@NotNull(message = "Escolha venda ou aluguel") Finalidade finalidade,
		@NotNull(message = "Escolha o tipo do imóvel") TipoImovel tipoImovel,
		@DecimalMin(value = "0.01", message = "O valor deve ser maior que zero") @Digits(integer = 13, fraction = 2,
				message = "Valor inválido") BigDecimal valor,
		@DecimalMin(value = "0", message = "Valor inválido") @Digits(integer = 13, fraction = 2,
				message = "Valor inválido") BigDecimal valorCondominio,
		@DecimalMin(value = "0", message = "Valor inválido") @Digits(integer = 13, fraction = 2,
				message = "Valor inválido") BigDecimal valorIptu,
		Periodicidade iptuPeriodicidade,
		@Pattern(regexp = "^$|\\d{5}-?\\d{3}", message = "CEP inválido") String cep,
		@NotBlank(message = "Informe o logradouro") @Size(max = 160, message = "Máximo de 160 caracteres") String logradouro,
		@Size(max = 20, message = "Máximo de 20 caracteres") String numero,
		@Size(max = 80, message = "Máximo de 80 caracteres") String complemento,
		@NotBlank(message = "Informe o bairro") @Size(max = 100, message = "Máximo de 100 caracteres") String bairro,
		@NotBlank(message = "Informe a cidade") @Size(max = 100, message = "Máximo de 100 caracteres") String cidade,
		@NotNull(message = "Informe a UF") @Pattern(regexp = "[A-Z]{2}", message = "UF inválida") String uf,
		@NotNull(message = "Informe os quartos") @Min(value = 0, message = "Valor inválido") @Max(value = 99, message = "Máximo de 99") Integer quartos,
		@NotNull(message = "Informe os banheiros") @Min(value = 0, message = "Valor inválido") @Max(value = 99, message = "Máximo de 99") Integer banheiros,
		@NotNull(message = "Informe as vagas") @Min(value = 0, message = "Valor inválido") @Max(value = 99, message = "Máximo de 99") Integer vagas,
		@NotNull(message = "Informe a disponibilidade") Boolean disponivel,
		Long condominioId,
		@NotNull(message = "Informe os canais") Set<@NotNull Canal> canais) {
}
