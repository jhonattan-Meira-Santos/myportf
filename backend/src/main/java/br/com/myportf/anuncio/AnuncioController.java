package br.com.myportf.anuncio;

import br.com.myportf.anuncio.AnuncioDtos.Detalhe;
import br.com.myportf.anuncio.AnuncioDtos.FotoDto;
import br.com.myportf.anuncio.AnuncioDtos.ItemPainel;
import br.com.myportf.anuncio.AnuncioDtos.Pagina;
import br.com.myportf.foto.FotoArmazenamento;
import br.com.myportf.integracao.Canal;
import br.com.myportf.seguranca.UsuarioLogado;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/painel/anuncios")
class AnuncioController {

	record Disponibilidade(@NotNull Boolean disponivel) {
	}

	private final AnuncioService servico;

	private final FotoArmazenamento armazenamento;

	AnuncioController(AnuncioService servico, FotoArmazenamento armazenamento) {
		this.servico = servico;
		this.armazenamento = armazenamento;
	}

	@GetMapping
	Pagina<ItemPainel> listar(@AuthenticationPrincipal UsuarioLogado logado, @RequestParam(defaultValue = "") String busca,
			@RequestParam(defaultValue = "0") int pagina) {
		return servico.listar(logado.corretorId(), busca, Math.max(0, pagina));
	}

	@GetMapping("/{id}")
	Detalhe ver(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id) {
		return servico.ver(logado.corretorId(), id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	Detalhe criar(@AuthenticationPrincipal UsuarioLogado logado, @Valid @RequestBody AnuncioRequest dados) {
		return servico.criar(logado.corretorId(), dados);
	}

	@PutMapping("/{id}")
	Detalhe editar(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id,
			@Valid @RequestBody AnuncioRequest dados) {
		return servico.editar(logado.corretorId(), id, dados);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void excluir(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id) {
		servico.excluir(logado.corretorId(), id);
	}

	@PostMapping("/{id}/publicar")
	Detalhe publicar(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id) {
		return servico.publicar(logado.corretorId(), id);
	}

	@PostMapping("/{id}/despublicar")
	Detalhe despublicar(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id) {
		return servico.despublicar(logado.corretorId(), id);
	}

	@PutMapping("/{id}/disponibilidade")
	Detalhe disponibilidade(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id,
			@Valid @RequestBody Disponibilidade dados) {
		return servico.alterarDisponibilidade(logado.corretorId(), id, dados.disponivel());
	}

	/** A imagem é processada fora da transação, para não segurar conexão nem trava do banco. */
	@PostMapping("/{id}/fotos")
	@ResponseStatus(HttpStatus.CREATED)
	FotoDto adicionarFoto(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id,
			@RequestParam MultipartFile arquivo) throws IOException {
		servico.conferirEspaco(logado.corretorId(), id);
		return servico.adicionarFoto(logado.corretorId(), id, armazenamento.salvar(arquivo.getBytes()));
	}

	@DeleteMapping("/{id}/fotos/{fotoId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void removerFoto(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id, @PathVariable Long fotoId) {
		servico.removerFoto(logado.corretorId(), id, fotoId);
	}

	@PutMapping("/{id}/fotos/ordem")
	List<FotoDto> ordenarFotos(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id,
			@RequestBody List<Long> ordem) {
		return servico.ordenarFotos(logado.corretorId(), id, ordem);
	}

	@PostMapping("/{id}/publicacoes/{canal}/tentar")
	Detalhe tentarNovamente(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id,
			@PathVariable Canal canal) {
		return servico.tentarNovamente(logado.corretorId(), id, canal);
	}

}
