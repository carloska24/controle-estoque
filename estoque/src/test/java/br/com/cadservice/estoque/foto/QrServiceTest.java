package br.com.cadservice.estoque.foto;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Teste de unidade puro: gera o QR e le de volta, como um leitor faria. */
class QrServiceTest {

    static String decodificar(byte[] png) throws Exception {
        BufferedImage imagem = ImageIO.read(new ByteArrayInputStream(png));
        return new MultiFormatReader()
                .decode(new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(imagem)))).getText();
    }

    @Test
    void qrGeradoLeDeVoltaOCodigoInterno() throws Exception {
        byte[] png = new QrService().gerarPng("P-00123", 400);

        assertThat(decodificar(png)).isEqualTo("P-00123");
    }

    @Test
    void imagemTemOTamanhoPedido() throws Exception {
        BufferedImage imagem = ImageIO.read(new ByteArrayInputStream(new QrService().gerarPng("P-00001", 300)));

        assertThat(imagem.getWidth()).isEqualTo(300);
        assertThat(imagem.getHeight()).isEqualTo(300);
    }
}
