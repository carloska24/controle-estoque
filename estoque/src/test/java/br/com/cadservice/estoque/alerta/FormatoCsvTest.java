package br.com.cadservice.estoque.alerta;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.cadservice.estoque.web.FormatoQuantidade;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Teste de unidade puro (sem Spring, sem banco): roda em milissegundos. */
class FormatoCsvTest {

    @Test
    void quantidadeSemZerosSobrandoEComVirgula() {
        assertThat(FormatoQuantidade.de(new BigDecimal("5.000"))).isEqualTo("5");
        assertThat(FormatoQuantidade.de(new BigDecimal("10.000"))).isEqualTo("10");
        assertThat(FormatoQuantidade.de(new BigDecimal("2.500"))).isEqualTo("2,5");
        assertThat(FormatoQuantidade.de(null)).isEmpty();
    }

    @Test
    void textoComPontoEVirgulaOuAspasVaiEntreAspas() {
        assertThat(ReposicaoController.texto("Correia")).isEqualTo("Correia");
        assertThat(ReposicaoController.texto("Bico; 0402")).isEqualTo("\"Bico; 0402\"");
        assertThat(ReposicaoController.texto("Bico 1/2\"")).isEqualTo("\"Bico 1/2\"\"\"");
        assertThat(ReposicaoController.texto(null)).isEmpty();
    }

    @Test
    void textoQueComecaComoFormulaNaoViraFormulaNoExcel() {
        assertThat(ReposicaoController.texto("=1+1")).isEqualTo("'=1+1");
        assertThat(ReposicaoController.texto("-5V")).isEqualTo("'-5V");
    }
}
