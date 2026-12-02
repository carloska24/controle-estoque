package br.com.cadservice.estoque.posicao;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.ReadOnlyProperty;
import org.springframework.data.relational.core.mapping.Table;

@Table("posicao")
public class Posicao {

    @Id
    private Long id;
    private String armario;
    private String prateleira;
    private String gaveta;

    // "codigo" e gerado pelo proprio banco (armario-prateleira-gaveta).
    // @ReadOnlyProperty diz ao Spring Data JDBC para nunca tentar
    // gravar esse campo -- so ler o valor que o Postgres calculou.
    @ReadOnlyProperty
    private String codigo;

    private boolean ativo;

    public Posicao() {
    }

    public Posicao(String armario, String prateleira, String gaveta) {
        this.armario = armario;
        this.prateleira = prateleira;
        this.gaveta = gaveta;
        this.ativo = true;
    }

    public Long getId() {
        return id;
    }

    public String getArmario() {
        return armario;
    }

    public String getPrateleira() {
        return prateleira;
    }

    public String getGaveta() {
        return gaveta;
    }

    public String getCodigo() {
        return codigo;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }
}
