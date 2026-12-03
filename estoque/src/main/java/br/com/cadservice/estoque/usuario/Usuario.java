package br.com.cadservice.estoque.usuario;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Espelha a tabela "usuario" do banco (schema.sql).
 * Com Spring Data JDBC, cada campo aqui corresponde direto a uma coluna
 * -- nao tem "magica" por baixo como no JPA/Hibernate.
 */
@Table("usuario")
public class Usuario {

    @Id
    private Long id;
    private String nome;
    private String login;
    private String senhaHash;
    private Perfil perfil;
    private boolean ativo;
    private Instant criadoEm;

    public Usuario() {
    }

    public Usuario(String nome, String login, String senhaHash, Perfil perfil) {
        this.nome = nome;
        this.login = login;
        this.senhaHash = senhaHash;
        this.perfil = perfil;
        this.ativo = true;
        this.criadoEm = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getLogin() {
        return login;
    }

    public String getSenhaHash() {
        return senhaHash;
    }

    public Perfil getPerfil() {
        return perfil;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public void setLogin(String login) {
        this.login = login;
    }

    public void setSenhaHash(String senhaHash) {
        this.senhaHash = senhaHash;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
