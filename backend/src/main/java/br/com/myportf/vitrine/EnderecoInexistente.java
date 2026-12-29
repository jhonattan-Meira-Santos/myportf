package br.com.myportf.vitrine;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** Navegador recebe a página do frontend; a API e os arquivos recebem um erro simples. */
@ControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
class EnderecoInexistente {

	private final PaginaController paginas;

	EnderecoInexistente(PaginaController paginas) {
		this.paginas = paginas;
	}

	@ExceptionHandler
	ResponseEntity<?> tratar(NoResourceFoundException e, HttpServletRequest request) {
		String aceita = request.getHeader(HttpHeaders.ACCEPT);
		if (aceita != null && aceita.contains("text/html") && !request.getRequestURI().startsWith("/api/")) {
			return paginas.naoEncontrada();
		}
		return ResponseEntity.status(HttpStatus.NOT_FOUND)
			.body(ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Endereço não encontrado."));
	}

}
