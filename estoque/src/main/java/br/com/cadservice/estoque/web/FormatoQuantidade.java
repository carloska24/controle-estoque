package br.com.cadservice.estoque.web;

import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/**
 * As quantidades sao NUMERIC(12,3) no banco, entao 5 chega como
 * "5.000" -- que no Brasil parece "cinco mil". Aqui viram "5" ou "2,5".
 *
 * O nome do bean ("qtd") permite usar direto no Thymeleaf:
 *   th:text="${@qtd.formatar(item.saldo)}"
 */
@Component("qtd")
public class FormatoQuantidade {

    public String formatar(BigDecimal valor) {
        return de(valor);
    }

    /** Versao estatica, para usar fora das telas (ex.: exportacao CSV). Nulo vira texto vazio. */
    public static String de(BigDecimal valor) {
        if (valor == null) {
            return "";
        }
        return valor.stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
