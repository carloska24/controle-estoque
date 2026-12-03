package br.com.cadservice.estoque.historico;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Uma linha do historico: uma movimentacao do livro-razao, so para leitura. */
public record HistoricoItem(LocalDateTime dataHora, String tipo, String condicao, BigDecimal quantidade,
        String unidade, String pecaNome, String codigoInterno, String posicao, String numeroLote,
        LocalDate validade, String maquinaNome, String motivo, String observacao, String usuarioNome,
        String autorizadoPorNome) {

    public String tipoDescricao() {
        return switch (tipo) {
            case "ENTRADA" -> "Entrada";
            case "SAIDA" -> "Retirada";
            case "DEVOLUCAO" -> "Devolução";
            case "AJUSTE_POS" -> "Ajuste +";
            default -> "Ajuste −";
        };
    }

    public boolean diminuiSaldo() {
        return "SAIDA".equals(tipo) || "AJUSTE_NEG".equals(tipo);
    }
}
