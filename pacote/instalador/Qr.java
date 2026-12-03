// Gera um QR code em PNG. Uso: java -cp core.jar;javase.jar Qr.java <texto> <arquivo.png>
// (o Java 21 roda arquivos .java direto, sem compilar antes)
import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import java.nio.file.Path;

public class Qr {
    public static void main(String[] args) throws Exception {
        BitMatrix matriz = new MultiFormatWriter().encode(args[0], BarcodeFormat.QR_CODE, 500, 500);
        MatrixToImageWriter.writeToPath(matriz, "PNG", Path.of(args[1]));
    }
}
