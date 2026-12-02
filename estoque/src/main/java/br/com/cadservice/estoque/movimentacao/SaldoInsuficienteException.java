package br.com.cadservice.estoque.movimentacao;

/**
 * Lancada pelo RetiradaService quando a soma do saldo disponivel (em
 * todos os lotes/posicoes) nao cobre a quantidade pedida. O banco ja
 * bloqueia saldo negativo por lote/posicao; esta excecao cobre o caso
 * de faltar saldo somando TODOS os lotes da peca.
 */
public class SaldoInsuficienteException extends RuntimeException {

    public SaldoInsuficienteException(String mensagem) {
        super(mensagem);
    }
}
