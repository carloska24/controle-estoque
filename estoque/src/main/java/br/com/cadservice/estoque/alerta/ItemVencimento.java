package br.com.cadservice.estoque.alerta;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Um lote com saldo que ja venceu ou vence em ate 30 dias. A faixa
 * (VENCIDO, ATE_7_DIAS, ATE_15_DIAS, ATE_30_DIAS) vem pronta da view
 * v_vencimentos do banco; aqui so traduzimos para texto da tela.
 */
public record ItemVencimento(Long pecaId, String nome, String numeroLote, LocalDate validade,
        int diasRestantes, String faixa, BigDecimal saldo) {

    public String faixaDescricao() {
        return switch (faixa) {
            case "VENCIDO" -> "Vencido";
            case "ATE_7_DIAS" -> "Até 7 dias";
            case "ATE_15_DIAS" -> "Até 15 dias";
            default -> "Até 30 dias";
        };
    }

    /** Frase curta para a tela: "vencido há 3 dias", "vence hoje", "vence em 5 dias". */
    public String prazoDescricao() {
        if (diasRestantes < 0) {
            int dias = -diasRestantes;
            return "vencido há " + dias + (dias == 1 ? " dia" : " dias");
        }
        if (diasRestantes == 0) {
            return "vence hoje";
        }
        return "vence em " + diasRestantes + (diasRestantes == 1 ? " dia" : " dias");
    }
}
