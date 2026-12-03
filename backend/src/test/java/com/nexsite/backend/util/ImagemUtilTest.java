package com.nexsite.backend.util;

import com.nexsite.backend.exception.RegraNegocioException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Unitário: ImagemUtil (conferir e regravar imagens)")
class ImagemUtilTest {

    /** Imagem de teste: metade esquerda vermelha, metade direita azul (para conferir a rotação). */
    static byte[] imagem(String formato, int largura, int altura) throws IOException {
        BufferedImage img = new BufferedImage(largura, altura, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, largura / 2, altura);
        g.setColor(Color.BLUE);
        g.fillRect(largura / 2, 0, largura - largura / 2, altura);
        g.dispose();
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        ImageIO.write(img, formato, saida);
        return saida.toByteArray();
    }

    private static BufferedImage abrir(byte[] bytes) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(bytes));
    }

    /** Põe um bloco EXIF (APP1) logo depois do FFD8, só com a tag de orientação. */
    private static byte[] comOrientacao(byte[] jpeg, int orientacao) {
        byte[] tiff = {
                'M', 'M', 0, 42, 0, 0, 0, 8,         // big-endian, IFD0 no deslocamento 8
                0, 1,                                 // 1 entrada
                0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, (byte) orientacao, 0, 0, // tag 0x0112, SHORT, 1 valor
                0, 0, 0, 0                            // sem próximo IFD
        };
        byte[] exif = new byte[6 + tiff.length];
        System.arraycopy("Exif\0\0".getBytes(StandardCharsets.ISO_8859_1), 0, exif, 0, 6);
        System.arraycopy(tiff, 0, exif, 6, tiff.length);
        int tamanho = exif.length + 2;
        byte[] saida = new byte[jpeg.length + 4 + exif.length];
        saida[0] = (byte) 0xFF;
        saida[1] = (byte) 0xD8;
        saida[2] = (byte) 0xFF;
        saida[3] = (byte) 0xE1;
        saida[4] = (byte) (tamanho >> 8);
        saida[5] = (byte) tamanho;
        System.arraycopy(exif, 0, saida, 6, exif.length);
        System.arraycopy(jpeg, 2, saida, 6 + exif.length, jpeg.length - 2);
        return saida;
    }

    @Test
    @DisplayName("PNG e JPEG são aceitos e o lado maior é reduzido até o limite (sem ampliar as pequenas)")
    void reduz() throws IOException {
        ImagemUtil.Imagem png = ImagemUtil.processar(imagem("png", 1000, 500), 400);
        assertThat(png.contentType()).isEqualTo("image/png");
        assertThat(png.largura()).isEqualTo(400);
        assertThat(png.altura()).isEqualTo(200);
        assertThat(abrir(png.bytes()).getWidth()).isEqualTo(400);

        ImagemUtil.Imagem jpeg = ImagemUtil.processar(imagem("jpeg", 300, 900), 600);
        assertThat(jpeg.contentType()).isEqualTo("image/jpeg");
        assertThat(jpeg.largura()).isEqualTo(200);
        assertThat(jpeg.altura()).isEqualTo(600);

        ImagemUtil.Imagem pequena = ImagemUtil.processar(imagem("png", 50, 40), 400);
        assertThat(pequena.largura()).isEqualTo(50);
        assertThat(pequena.altura()).isEqualTo(40);
    }

    @Test
    @DisplayName("a imagem é regravada: conteúdo escondido depois da imagem e o EXIF não chegam ao resultado")
    void regrava() throws IOException {
        byte[] escondido = "<script>alert(1)</script> GPS -16.68 -49.25".getBytes(StandardCharsets.UTF_8);
        byte[] original = imagem("jpeg", 200, 100);
        byte[] comLixo = new byte[original.length + escondido.length];
        System.arraycopy(original, 0, comLixo, 0, original.length);
        System.arraycopy(escondido, 0, comLixo, original.length, escondido.length);

        byte[] resultado = ImagemUtil.processar(comOrientacao(comLixo, 1), 1600).bytes();
        String texto = new String(resultado, StandardCharsets.ISO_8859_1);
        assertThat(texto).doesNotContain("script").doesNotContain("GPS").doesNotContain("Exif");
        assertThat(abrir(resultado)).isNotNull();
    }

    @Test
    @DisplayName("a orientação do celular (EXIF 6 = girar 90°) é aplicada: a foto deitada fica em pé")
    void orientacao() throws IOException {
        byte[] deitada = comOrientacao(imagem("jpeg", 200, 100), 6);
        assertThat(ImagemUtil.orientacaoExif(deitada)).isEqualTo(6);

        ImagemUtil.Imagem resultado = ImagemUtil.processar(deitada, 1600);
        assertThat(resultado.largura()).isEqualTo(100);
        assertThat(resultado.altura()).isEqualTo(200);
        // girando 90° no sentido horário, a metade esquerda (vermelha) vai para cima
        BufferedImage img = abrir(resultado.bytes());
        assertThat(new Color(img.getRGB(50, 20)).getRed()).isGreaterThan(200);
        assertThat(new Color(img.getRGB(50, 180)).getBlue()).isGreaterThan(200);

        assertThat(ImagemUtil.orientacaoExif(imagem("jpeg", 10, 10))).isEqualTo(1);
    }

    @Test
    @DisplayName("recusa GIF, texto, SVG, arquivo vazio, acima de 2 MB, PNG quebrado e dimensões absurdas")
    void recusa() throws IOException {
        assertThatThrownBy(() -> ImagemUtil.processar(imagem("gif", 10, 10), 400))
                .isInstanceOf(RegraNegocioException.class).hasMessage("Envie uma imagem JPEG ou PNG.");
        assertThatThrownBy(() -> ImagemUtil.processar("<svg onload=alert(1)></svg>".getBytes(StandardCharsets.UTF_8), 400))
                .hasMessage("Envie uma imagem JPEG ou PNG.");
        assertThatThrownBy(() -> ImagemUtil.processar(new byte[0], 400)).hasMessage("Escolha uma imagem.");
        assertThatThrownBy(() -> ImagemUtil.processar(new byte[ImagemUtil.TAMANHO_MAXIMO + 1], 400))
                .hasMessage("A imagem pode ter no máximo 2 MB.");

        byte[] quebrado = imagem("png", 20, 20);
        byte[] cortado = java.util.Arrays.copyOf(quebrado, 30);
        assertThatThrownBy(() -> ImagemUtil.processar(cortado, 400))
                .hasMessage("Não foi possível ler a imagem. Tente outro arquivo.");

        assertThatThrownBy(() -> ImagemUtil.processar(imagem("png", 9000, 2), 400))
                .hasMessage("A imagem é grande demais. Use uma de até 8000 x 8000 pixels.");
    }
}
