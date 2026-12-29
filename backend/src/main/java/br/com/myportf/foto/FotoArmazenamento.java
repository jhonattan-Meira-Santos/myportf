package br.com.myportf.foto;

import br.com.myportf.config.AppProperties;
import br.com.myportf.config.RegraException;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import net.coobird.thumbnailator.Thumbnails;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Guarda cada foto em WebP (grande e miniatura). O original é descartado e, como a imagem é
 * regravada, metadados como a localização GPS não são mantidos.
 * O JPEG só existe para a Meta e para a prévia de links, e é gerado quando necessário.
 */
@Service
public class FotoArmazenamento {

	private static final Logger log = LoggerFactory.getLogger(FotoArmazenamento.class);

	private static final Set<String> FORMATOS = Set.of("jpeg", "jpg", "png", "webp");

	private static final int LADO_GRANDE = 1920;

	private static final int LADO_MINIATURA = 480;

	/** Largura mínima aceita pelo Instagram. */
	private static final int LADO_MINIMO = 320;

	private static final int LADO_JPEG = 1440;

	/** Proporções aceitas pelo Instagram: de 4:5 a 1,91:1. */
	private static final double PROPORCAO_MINIMA = 0.8;

	private static final double PROPORCAO_MAXIMA = 1.91;

	public record Foto(String arquivo, int largura, int altura) {
	}

	private final Path diretorio;

	private final long maximoPixels;

	private final float qualidade;

	/** Decodificar consome muita memória; limita quantas imagens são processadas ao mesmo tempo. */
	private final Semaphore vagas = new Semaphore(3);

	public FotoArmazenamento(AppProperties props) {
		this.diretorio = props.fotos().caminho();
		this.maximoPixels = props.fotos().maximoPixels();
		this.qualidade = props.fotos().qualidadeWebp();
	}

	public Foto salvar(byte[] conteudo) {
		validar(conteudo);
		vagas.acquireUninterruptibly();
		String id = UUID.randomUUID().toString();
		String arquivo = id.substring(0, 2) + "/" + id + ".webp";
		try {
			BufferedImage grande = reduzir(conteudo);
			BufferedImage miniatura = limitar(grande, LADO_MINIATURA);
			Files.createDirectories(caminho(arquivo).getParent());
			gravar(grande, "webp", qualidade, caminho(arquivo));
			gravar(miniatura, "webp", qualidade, caminho(miniatura(arquivo)));
			return new Foto(arquivo, grande.getWidth(), grande.getHeight());
		}
		catch (IOException e) {
			apagar(arquivo);
			log.warn("Falha ao processar foto enviada", e);
			throw new RegraException("Não foi possível ler esta foto. Tente salvá-la novamente como JPEG.");
		}
		finally {
			vagas.release();
		}
	}

	/** Cópia JPEG na proporção aceita pelas redes, criada na primeira vez que é pedida. */
	public String jpeg(String arquivo) {
		String nome = arquivo.replace(".webp", ".jpg");
		if (!Files.exists(caminho(nome))) {
			try {
				BufferedImage imagem = limitar(recortar(ImageIO.read(caminho(arquivo).toFile())), LADO_JPEG);
				gravar(imagem, "jpeg", 0.88f, caminho(nome));
			}
			catch (IOException e) {
				throw new UncheckedIOException("Falha ao gerar JPEG de " + arquivo, e);
			}
		}
		return nome;
	}

	/** Se a transação falhar, a foto continua no disco e no banco. */
	public void apagarAposCommit(Collection<String> arquivos) {
		aoTerminar(arquivos, TransactionSynchronization.STATUS_COMMITTED);
	}

	/** Não deixa arquivo órfão quando a gravação no banco falha. */
	public void apagarSeDesfizer(String arquivo) {
		aoTerminar(Set.of(arquivo), TransactionSynchronization.STATUS_ROLLED_BACK);
	}

	public static String miniatura(String arquivo) {
		return arquivo.replace(".webp", "-mini.webp");
	}

	private void aoTerminar(Collection<String> arquivos, int situacao) {
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCompletion(int status) {
				if (status == situacao) {
					arquivos.forEach(FotoArmazenamento.this::apagar);
				}
			}
		});
	}

	private void apagar(String arquivo) {
		for (String nome : new String[] { arquivo, miniatura(arquivo), arquivo.replace(".webp", ".jpg") }) {
			try {
				Files.deleteIfExists(caminho(nome));
			}
			catch (IOException e) {
				log.warn("Não foi possível apagar a foto {}", nome, e);
			}
		}
	}

	/** Confere o conteúdo real, não a extensão, e lê só o cabeçalho para medir a imagem. */
	private void validar(byte[] conteudo) {
		try (ImageInputStream entrada = ImageIO.createImageInputStream(new ByteArrayInputStream(conteudo))) {
			Iterator<ImageReader> leitores = ImageIO.getImageReaders(entrada);
			if (!leitores.hasNext()) {
				throw formatoInvalido();
			}
			ImageReader leitor = leitores.next();
			try {
				if (!FORMATOS.contains(leitor.getFormatName().toLowerCase(Locale.ROOT))) {
					throw formatoInvalido();
				}
				leitor.setInput(entrada);
				long largura = leitor.getWidth(0);
				long altura = leitor.getHeight(0);
				if (largura * altura > maximoPixels) {
					throw new RegraException("A foto tem resolução maior que o permitido.");
				}
				if (Math.min(largura, altura) < LADO_MINIMO) {
					throw new RegraException("A foto é pequena demais. O mínimo é 320 pixels em cada lado.");
				}
			}
			finally {
				leitor.dispose();
			}
		}
		catch (IOException e) {
			throw formatoInvalido();
		}
	}

	private static RegraException formatoInvalido() {
		return new RegraException("Formato não aceito. Envie fotos em JPEG, PNG ou WebP.");
	}

	/** O Thumbnailator aplica a rotação do EXIF, comum em fotos de celular. */
	private static BufferedImage reduzir(byte[] conteudo) throws IOException {
		BufferedImage imagem = Thumbnails.of(new ByteArrayInputStream(conteudo)).scale(1).asBufferedImage();
		return limitar(imagem, LADO_GRANDE);
	}

	/** Reduz ao lado máximo, sem ampliar, sobre fundo branco (PNG e WebP podem ter transparência). */
	private static BufferedImage limitar(BufferedImage imagem, int lado) throws IOException {
		double escala = Math.min(1, (double) lado / Math.max(imagem.getWidth(), imagem.getHeight()));
		BufferedImage reduzida = escala == 1 ? imagem : Thumbnails.of(imagem).scale(escala).asBufferedImage();
		BufferedImage rgb = new BufferedImage(reduzida.getWidth(), reduzida.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = rgb.createGraphics();
		g.drawImage(reduzida, 0, 0, Color.WHITE, null);
		g.dispose();
		return rgb;
	}

	private static BufferedImage recortar(BufferedImage imagem) {
		int largura = imagem.getWidth();
		int altura = imagem.getHeight();
		double proporcao = (double) largura / altura;
		if (proporcao < PROPORCAO_MINIMA) {
			altura = (int) (largura / PROPORCAO_MINIMA);
		}
		else if (proporcao > PROPORCAO_MAXIMA) {
			largura = (int) (altura * PROPORCAO_MAXIMA);
		}
		return imagem.getSubimage((imagem.getWidth() - largura) / 2, (imagem.getHeight() - altura) / 2, largura, altura);
	}

	/** Grava em arquivo temporário e renomeia, para nunca servir uma imagem pela metade. */
	private static void gravar(BufferedImage imagem, String formato, float qualidade, Path destino) throws IOException {
		Path temporario = Files.createTempFile(destino.getParent(), "parcial-", ".tmp");
		ImageWriter escritor = ImageIO.getImageWritersByFormatName(formato).next();
		try {
			ImageWriteParam parametros = escritor.getDefaultWriteParam();
			parametros.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
			parametros.setCompressionType(parametros.getCompressionTypes()[0]);
			parametros.setCompressionQuality(qualidade);
			try (ImageOutputStream saida = ImageIO.createImageOutputStream(temporario.toFile())) {
				escritor.setOutput(saida);
				escritor.write(null, new IIOImage(imagem, null, null), parametros);
			}
			// createTempFile cria com permissão só do dono; um proxy pode servir as fotos direto do disco.
			temporario.toFile().setReadable(true, false);
			Files.move(temporario, destino, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		}
		finally {
			escritor.dispose();
			Files.deleteIfExists(temporario);
		}
	}

	private Path caminho(String arquivo) {
		return diretorio.resolve(arquivo);
	}

}
