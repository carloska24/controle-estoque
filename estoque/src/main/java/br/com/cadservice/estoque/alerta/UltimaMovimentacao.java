package br.com.cadservice.estoque.alerta;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Uma linha do bloco "Ultimas movimentacoes" do painel. maquinaNome so existe em retirada. */
public record UltimaMovimentacao(LocalDateTime dataHora, String tipo, String condicao, BigDecimal quantidade,
        String unidade, String pecaNome, String usuarioNome, String posicao, String maquinaNome) {

    public String tipoDescricao() {
        return switch (tipo) {
            case "ENTRADA" -> "Entrada";
            case "SAIDA" -> "Retirada";
            case "DEVOLUCAO" -> "Devolução";
            case "AJUSTE_POS" -> "Ajuste +";
            default -> "Ajuste −";
        };
    }

    /** Saidas de estoque (retirada e ajuste negativo) aparecem em vermelho na tela. */
    public boolean diminuiSaldo() {
        return "SAIDA".equals(tipo) || "AJUSTE_NEG".equals(tipo);
    }
}
