package br.com.cadservice.estoque.fornecedor;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("fornecedor")
public class Fornecedor {

    @Id
    private Long id;
    private String nome;
    private String contato;
    private boolean ativo;

    public Fornecedor() {
    }

    public Fornecedor(String nome, String contato) {
        this.nome = nome;
        this.contato = contato;
        this.ativo = true;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getContato() {
        return contato;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }
}
