package br.com.cadservice.estoque.historico;

import java.util.List;

/** Uma pagina de resultados. temProxima = existe pelo menos mais uma pagina depois desta. */
public record PaginaHistorico(List<HistoricoItem> itens, int pagina, boolean temProxima) {

    public boolean temAnterior() {
        return pagina > 0;
    }
}
