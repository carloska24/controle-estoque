package br.com.cadservice.estoque.maquina;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("maquina")
public class Maquina {

    @Id
    private Long id;
    private String nome;
    private String modelo;
    private String linha;
    private boolean ativo;

    public Maquina() {
    }

    public Maquina(String nome, String modelo, String linha) {
        this.nome = nome;
        this.modelo = modelo;
        this.linha = linha;
        this.ativo = true;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getModelo() {
        return modelo;
    }

    public String getLinha() {
        return linha;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }
}
