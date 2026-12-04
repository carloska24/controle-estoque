package br.com.cadservice.estoque.alerta;

import br.com.cadservice.estoque.web.FormatoQuantidade;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Exporta a lista "Reposicao necessaria" como CSV, que o Excel abre
 * direto. Detalhes para o Excel em portugues abrir certinho:
 * - separador ";" (o Excel brasileiro usa ";" porque "," e decimal);
 * - numero com virgula (2,5 e nao 2.5), via FormatoQuantidade;
 * - BOM UTF-8 no inicio (﻿), senao os acentos viram simbolos.
 */
@Controller
public class ReposicaoController {

    private final AlertaService alertaService;

    public ReposicaoController(AlertaService alertaService) {
        this.alertaService = alertaService;
    }

    @GetMapping("/reposicao.csv")
    public ResponseEntity<byte[]> exportarCsv() {
        StringBuilder csv = new StringBuilder("﻿");
        csv.append("Código interno;Part number;Peça;Unidade;Saldo disponível;Ponto de pedido;Quantidade sugerida\r\n");
        for (ItemReposicao item : alertaService.reposicao()) {
            csv.append(texto(item.codigoInterno())).append(';')
                    .append(texto(item.partNumber())).append(';')
                    .append(texto(item.nome())).append(';')
                    .append(texto(item.unidade())).append(';')
                    .append(numero(item.saldoDisponivel())).append(';')
                    .append(numero(item.pontoPedido())).append(';')
                    .append(numero(item.qtdSugerida())).append("\r\n");
        }

        String arquivo = "reposicao-" + LocalDate.now() + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + arquivo + "\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Se o texto tiver ; aspas ou quebra de linha, vai entre aspas (aspas
     * internas dobradas). Texto que comeca com = + - @ ganha um apostrofo
     * na frente: sem isso o Excel tentaria executar como formula.
     */
    static String texto(String valor) {
        if (valor == null) {
            return "";
        }
        if (!valor.isEmpty() && "=+-@".indexOf(valor.charAt(0)) >= 0) {
            valor = "'" + valor;
        }
        if (valor.contains(";") || valor.contains("\"") || valor.contains("\n") || valor.contains("\r")) {
            return "\"" + valor.replace("\"", "\"\"") + "\"";
        }
        return valor;
    }

    static String numero(BigDecimal valor) {
        return FormatoQuantidade.de(valor);
    }
}
