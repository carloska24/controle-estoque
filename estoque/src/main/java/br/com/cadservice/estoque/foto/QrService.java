package br.com.cadservice.estoque.foto;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Gera o QR Code (imagem PNG) da etiqueta. O conteudo e o codigo interno
 * da peca (ex.: P-00123), o mesmo texto que a tela de retirada ja entende.
 */
@Service
public class QrService {

    public byte[] gerarPng(String texto, int tamanho) {
        try {
            // Correcao de erro M (~15%): a etiqueta ainda le mesmo meio riscada ou suja.
            BitMatrix matriz = new QRCodeWriter().encode(texto, BarcodeFormat.QR_CODE, tamanho, tamanho,
                    Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M, EncodeHintType.MARGIN, 1));
            ByteArrayOutputStream saida = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matriz, "PNG", saida);
            return saida.toByteArray();
        } catch (WriterException | IOException e) {
            throw new IllegalStateException("Não foi possível gerar o QR Code.", e);
        }
    }
}
