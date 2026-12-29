package br.com.myportf.seguranca;

import br.com.myportf.config.RegraException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Em memória: suficiente para uma única instância da aplicação. */
@Component
class LimitadorDeLogin {

	private static final Duration JANELA = Duration.ofMinutes(15);

	private static final int MAXIMO_POR_CONTA = 5;

	private static final int MAXIMO_POR_IP = 30;

	private record Falhas(int quantidade, Instant ate) {
	}

	private final Map<String, Falhas> falhas = new ConcurrentHashMap<>();

	private final Clock relogio;

	LimitadorDeLogin(Clock relogio) {
		this.relogio = relogio;
	}

	void verificar(String email, String ip) {
		if (excedeu(chaveConta(email, ip), MAXIMO_POR_CONTA) || excedeu(ip, MAXIMO_POR_IP)) {
			throw new RegraException("Muitas tentativas de login. Aguarde 15 minutos e tente de novo.");
		}
	}

	void registrarFalha(String email, String ip) {
		somar(chaveConta(email, ip));
		somar(ip);
	}

	void limpar(String email, String ip) {
		falhas.remove(chaveConta(email, ip));
	}

	@Scheduled(fixedDelay = 10, timeUnit = java.util.concurrent.TimeUnit.MINUTES)
	void descartarVencidas() {
		falhas.values().removeIf(f -> f.ate().isBefore(relogio.instant()));
	}

	private boolean excedeu(String chave, int maximo) {
		Falhas f = falhas.get(chave);
		return f != null && f.ate().isAfter(relogio.instant()) && f.quantidade() >= maximo;
	}

	private void somar(String chave) {
		Instant agora = relogio.instant();
		falhas.compute(chave, (k, f) -> f == null || f.ate().isBefore(agora) ? new Falhas(1, agora.plus(JANELA))
				: new Falhas(f.quantidade() + 1, f.ate()));
	}

	private static String chaveConta(String email, String ip) {
		return email + "|" + ip;
	}

}
