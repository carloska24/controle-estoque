package br.com.cadservice.estoque.movimentacao;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Uma retirada (SAIDA) que ainda tem quantidade pendente de devolucao
 * -- usada so para montar a lista de escolha na tela de devolucao.
 */
public record SaidaPendente(Long id, String codigoInterno, String nome, String condicao, BigDecimal pendente,
        Instant dataHora) {
}
