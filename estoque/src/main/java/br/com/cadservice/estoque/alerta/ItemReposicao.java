package br.com.cadservice.estoque.alerta;

import java.math.BigDecimal;

/**
 * Uma linha da lista "Reposicao necessaria": peca cujo saldo
 * disponivel (NOVA + USADA) chegou no ponto de pedido ou abaixo dele.
 * qtdSugerida pode ser nula (campo opcional no cadastro da peca).
 */
public record ItemReposicao(Long pecaId, String codigoInterno, String nome, String unidade,
        BigDecimal saldoDisponivel, BigDecimal pontoPedido, BigDecimal qtdSugerida) {
}
