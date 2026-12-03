package com.nexsite.backend.util;

import com.nexsite.backend.exception.RegraNegocioException;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;

/**
 * Confere e REGRAVA as imagens enviadas pelas empresas (logo e fotos).
 *  - Só JPEG e PNG, conferidos pelos primeiros bytes do arquivo (não pelo nome nem pelo tipo que o navegador diz).
 *  - Dimensões absurdas são recusadas antes de abrir a imagem (evita estourar a memória com um arquivo pequeno).
 *  - A imagem é redesenhada do zero e salva de novo: o resultado não leva nenhum dado escondido do original
 *    (localização GPS, modelo do celular, comentários, conteúdo extra colado depois da imagem).
 *  - A orientação gravada pelo celular (EXIF) é aplicada antes, senão a foto em pé ficaria deitada.
 *  - O lado maior é reduzido até o limite pedido (as menores não são ampliadas).
 */
public final class ImagemUtil {

    public static final int TAMANHO_MAXIMO = 2 * 1024 * 1024; // 2 MB
    static final int LADO_MAXIMO_ORIGINAL = 8000;
    static final long PIXELS_MAXIMOS_ORIGINAL = 40_000_000L;
    static final String FORMATO_INVALIDO = "Envie uma imagem JPEG ou PNG.";

    public record Imagem(byte[] bytes, String contentType, int largura, int altura) {}

    private ImagemUtil() {}

    public static Imagem processar(byte[] dados, int ladoMaximo) {
        if (dados == null || dados.length == 0) throw new RegraNegocioException("Escolha uma imagem.");
        if (dados.length > TAMANHO_MAXIMO) throw new RegraNegocioException("A imagem pode ter no máximo 2 MB.");

        boolean png = ehPng(dados);
        if (!png && !ehJpeg(dados)) throw new RegraNegocioException(FORMATO_INVALIDO);

        BufferedImage original = ler(dados, png ? "png" : "jpeg");
        if (!png) original = aplicarOrientacao(original, orientacaoExif(dados));
        BufferedImage final_ = redimensionar(original, ladoMaximo, png);

        byte[] saida = png ? gravarPng(final_) : gravarJpeg(final_);
        return new Imagem(saida, png ? "image/png" : "image/jpeg", final_.getWidth(), final_.getHeight());
    }

    // ---------- tipo pelo conteúdo ----------

    static boolean ehJpeg(byte[] d) {
        return d.length > 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF;
    }

    static boolean ehPng(byte[] d) {
        byte[] assinatura = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
        if (d.length < assinatura.length) return false;
        for (int i = 0; i < assinatura.length; i++) if (d[i] != assinatura[i]) return false;
        return true;
    }

    // ---------- leitura com limite de tamanho ----------

    private static BufferedImage ler(byte[] dados, String formato) {
        try (ImageInputStream entrada = ImageIO.createImageInputStream(new ByteArrayInputStream(dados))) {
            Iterator<ImageReader> leitores = ImageIO.getImageReadersByFormatName(formato);
            if (!leitores.hasNext()) throw new RegraNegocioException(FORMATO_INVALIDO);
            ImageReader leitor = leitores.next();
            try {
                leitor.setInput(entrada, true, true);
                int largura = leitor.getWidth(0);
                int altura = leitor.getHeight(0);
                if (largura <= 0 || altura <= 0 || largura > LADO_MAXIMO_ORIGINAL || altura > LADO_MAXIMO_ORIGINAL
                        || (long) largura * altura > PIXELS_MAXIMOS_ORIGINAL) {
                    throw new RegraNegocioException("A imagem é grande demais. Use uma de até 8000 x 8000 pixels.");
                }
                BufferedImage imagem = leitor.read(0);
                if (imagem == null) throw new RegraNegocioException("Não foi possível ler a imagem. Tente outro arquivo.");
                return imagem;
            } finally {
                leitor.dispose();
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof RegraNegocioException r) throw r;
            // arquivo corrompido, cortado ou num formato que o Java não lê (ex.: JPEG CMYK)
            throw new RegraNegocioException("Não foi possível ler a imagem. Tente outro arquivo.");
        }
    }

    // ---------- orientação do celular (EXIF, tag 0x0112) ----------

    /** Devolve 1 a 8 (1 = normal). Qualquer problema na leitura conta como 1. */
    static int orientacaoExif(byte[] d) {
        try {
            int i = 2; // depois do FFD8
            while (i + 4 <= d.length && (d[i] & 0xFF) == 0xFF) {
                int marcador = d[i + 1] & 0xFF;
                if (marcador == 0xDA || marcador == 0xD9) break; // começo dos dados da imagem: não há mais cabeçalhos
                int tamanho = ((d[i + 2] & 0xFF) << 8) | (d[i + 3] & 0xFF);
                if (tamanho < 2) break;
                int inicio = i + 4;
                if (marcador == 0xE1 && tamanho >= 16 && inicio + 6 <= d.length
                        && d[inicio] == 'E' && d[inicio + 1] == 'x' && d[inicio + 2] == 'i' && d[inicio + 3] == 'f') {
                    return lerOrientacaoTiff(d, inicio + 6, Math.min(d.length, i + 2 + tamanho));
                }
                i += 2 + tamanho;
            }
        } catch (RuntimeException ignorada) {
            // EXIF malformado: segue como "normal"
        }
        return 1;
    }

    private static int lerOrientacaoTiff(byte[] d, int base, int fim) {
        boolean intel = d[base] == 'I' && d[base + 1] == 'I';
        int ifd = base + ler32(d, base + 4, intel);
        if (ifd + 2 > fim) return 1;
        int entradas = ler16(d, ifd, intel);
        for (int n = 0; n < entradas; n++) {
            int e = ifd + 2 + n * 12;
            if (e + 12 > fim) break;
            if (ler16(d, e, intel) == 0x0112) {
                int valor = ler16(d, e + 8, intel);
                return valor >= 1 && valor <= 8 ? valor : 1;
            }
        }
        return 1;
    }

    private static int ler16(byte[] d, int i, boolean intel) {
        int a = d[i] & 0xFF, b = d[i + 1] & 0xFF;
        return intel ? (b << 8) | a : (a << 8) | b;
    }

    private static int ler32(byte[] d, int i, boolean intel) {
        return intel
                ? (d[i] & 0xFF) | (d[i + 1] & 0xFF) << 8 | (d[i + 2] & 0xFF) << 16 | (d[i + 3] & 0xFF) << 24
                : (d[i] & 0xFF) << 24 | (d[i + 1] & 0xFF) << 16 | (d[i + 2] & 0xFF) << 8 | (d[i + 3] & 0xFF);
    }

    static BufferedImage aplicarOrientacao(BufferedImage img, int orientacao) {
        if (orientacao <= 1 || orientacao > 8) return img;
        int w = img.getWidth(), h = img.getHeight();
        boolean troca = orientacao >= 5; // 5 a 8 giram 90°: largura e altura trocam
        AffineTransform t = new AffineTransform();
        switch (orientacao) {
            case 2 -> { t.translate(w, 0); t.scale(-1, 1); }
            case 3 -> { t.translate(w, h); t.rotate(Math.PI); }
            case 4 -> { t.translate(0, h); t.scale(1, -1); }
            case 5 -> { t.rotate(-Math.PI / 2); t.scale(-1, 1); }
            case 6 -> { t.translate(h, 0); t.rotate(Math.PI / 2); }
            case 7 -> { t.scale(-1, 1); t.translate(-h, 0); t.translate(0, w); t.rotate(3 * Math.PI / 2); }
            case 8 -> { t.translate(0, w); t.rotate(3 * Math.PI / 2); }
            default -> { }
        }
        BufferedImage saida = new BufferedImage(troca ? h : w, troca ? w : h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = saida.createGraphics();
        try {
            g.drawImage(img, t, null);
        } finally {
            g.dispose();
        }
        return saida;
    }

    // ---------- redimensionar e gravar ----------

    private static BufferedImage redimensionar(BufferedImage img, int ladoMaximo, boolean comTransparencia) {
        int w = img.getWidth(), h = img.getHeight();
        double escala = Math.min(1.0, (double) ladoMaximo / Math.max(w, h));
        int nw = Math.max(1, (int) Math.round(w * escala));
        int nh = Math.max(1, (int) Math.round(h * escala));
        // Sempre desenha numa imagem nova: é isso que deixa para trás tudo que não é pixel
        BufferedImage saida = new BufferedImage(nw, nh, comTransparencia ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        Graphics2D g = saida.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (!comTransparencia) {
                g.setColor(java.awt.Color.WHITE);
                g.fillRect(0, 0, nw, nh);
            }
            g.drawImage(img, 0, 0, nw, nh, null);
        } finally {
            g.dispose();
        }
        return saida;
    }

    private static byte[] gravarPng(BufferedImage img) {
        try {
            ByteArrayOutputStream saida = new ByteArrayOutputStream();
            ImageIO.write(img, "png", saida);
            return saida.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao gravar PNG", e);
        }
    }

    private static byte[] gravarJpeg(BufferedImage img) {
        ImageWriter escritor = ImageIO.getImageWritersByFormatName("jpeg").next();
        try (ByteArrayOutputStream saida = new ByteArrayOutputStream();
             ImageOutputStream destino = ImageIO.createImageOutputStream(saida)) {
            escritor.setOutput(destino);
            ImageWriteParam parametros = escritor.getDefaultWriteParam();
            parametros.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            parametros.setCompressionQuality(0.85f);
            escritor.write(null, new IIOImage(img, null, null), parametros);
            destino.flush();
            return saida.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao gravar JPEG", e);
        } finally {
            escritor.dispose();
        }
    }
}
