package br.com.cadservice.estoque.fabricante;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("fabricante")
public class Fabricante {

    @Id
    private Long id;
    private String nome;
    private boolean ativo;

    public Fabricante() {
    }

    public Fabricante(String nome) {
        this.nome = nome;
        this.ativo = true;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }
}
