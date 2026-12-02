package br.com.cadservice.estoque.movimentacao;

/**
 * Lancada quando uma retirada de peca USADA nao tem autorizacao
 * valida de um ADMIN (nem o usuario logado e ADMIN, nem foi digitado
 * login+senha de um ADMIN ativo na propria tela).
 */
public class AutorizacaoNecessariaException extends RuntimeException {

    public AutorizacaoNecessariaException(String mensagem) {
        super(mensagem);
    }
}
