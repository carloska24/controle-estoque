package br.com.cadservice.estoque.pesquisa;

import java.math.BigDecimal;
import java.util.List;

/**
 * Uma linha do resultado da busca. "posicoes" comeca vazia e e
 * preenchida depois (numa segunda consulta), por isso precisa ser
 * uma lista editavel -- nao List.of().
 */
public record PecaResultado(Long pecaId, String codigoInterno, String nome, String fabricanteNome,
        BigDecimal saldoDisponivel, BigDecimal pontoPedido, List<String> posicoes, String fotoCaminho) {

    public boolean isAbaixoPontoPedido() {
        return pontoPedido != null && saldoDisponivel != null && saldoDisponivel.compareTo(pontoPedido) <= 0;
    }
}
