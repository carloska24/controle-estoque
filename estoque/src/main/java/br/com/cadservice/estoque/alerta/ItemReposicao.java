package br.com.cadservice.estoque.alerta;

import java.math.BigDecimal;

/**
 * Uma linha da lista "Reposicao necessaria": peca cujo saldo
 * disponivel (NOVA + USADA) chegou no ponto de pedido ou abaixo dele.
 * partNumber e qtdSugerida podem ser nulos (campo opcional no cadastro da peca).
 */
public record ItemReposicao(Long pecaId, String codigoInterno, String partNumber, String nome, String unidade,
        BigDecimal saldoDisponivel, BigDecimal pontoPedido, BigDecimal qtdSugerida) {
}
