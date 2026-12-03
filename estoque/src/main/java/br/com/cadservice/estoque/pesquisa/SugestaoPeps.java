package br.com.cadservice.estoque.pesquisa;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Um lote/posicao de onde a peca deve sair primeiro (criterio PEPS). */
public record SugestaoPeps(String condicao, String posicao, LocalDate validade, BigDecimal saldo) {
}
