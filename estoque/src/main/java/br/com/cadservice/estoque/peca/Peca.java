package br.com.cadservice.estoque.peca;

import java.math.BigDecimal;
import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("peca")
public class Peca {

    @Id
    private Long id;
    private String codigoInterno;
    private String codigoBarras;
    private String partNumber;
    private String nome;
    private String descricao;
    private String unidade;
    private Long fabricanteId;
    private boolean controlaValidade;
    private BigDecimal pontoPedido;
    private BigDecimal qtdSugerida;
    private String fotoCaminho; // nome do arquivo da foto (opcional); null = sem foto
    private boolean ativo;
    private Long criadoPor;
    private Instant criadoEm;

    public Peca() {
    }

    public Peca(String codigoInterno, String codigoBarras, String partNumber, String nome, String descricao,
            String unidade, Long fabricanteId, boolean controlaValidade, BigDecimal pontoPedido,
            BigDecimal qtdSugerida, Long criadoPor) {
        this.codigoInterno = codigoInterno;
        this.codigoBarras = codigoBarras;
        this.partNumber = partNumber;
        this.nome = nome;
        this.descricao = descricao;
        this.unidade = unidade;
        this.fabricanteId = fabricanteId;
        this.controlaValidade = controlaValidade;
        this.pontoPedido = pontoPedido;
        this.qtdSugerida = qtdSugerida;
        this.ativo = true;
        this.criadoPor = criadoPor;
        this.criadoEm = Instant.now();
    }

    /**
     * Troca os dados editaveis da ficha. Nao mexe no codigo interno, na foto, em quem
     * cadastrou nem na data de cadastro, e preserva a descricao antiga (que a tela nao mostra mais).
     */
    public void atualizarDados(String codigoBarras, String partNumber, String nome, String unidade,
            Long fabricanteId, boolean controlaValidade, BigDecimal pontoPedido, BigDecimal qtdSugerida) {
        this.codigoBarras = codigoBarras;
        this.partNumber = partNumber;
        this.nome = nome;
        this.unidade = unidade;
        this.fabricanteId = fabricanteId;
        this.controlaValidade = controlaValidade;
        this.pontoPedido = pontoPedido;
        this.qtdSugerida = qtdSugerida;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    public Long getId() {
        return id;
    }

    public String getCodigoInterno() {
        return codigoInterno;
    }

    public void setCodigoInterno(String codigoInterno) {
        this.codigoInterno = codigoInterno;
    }

    public String getCodigoBarras() {
        return codigoBarras;
    }

    public String getPartNumber() {
        return partNumber;
    }

    public String getNome() {
        return nome;
    }

    public String getDescricao() {
        return descricao;
    }

    public String getUnidade() {
        return unidade;
    }

    public Long getFabricanteId() {
        return fabricanteId;
    }

    public boolean isControlaValidade() {
        return controlaValidade;
    }

    public BigDecimal getPontoPedido() {
        return pontoPedido;
    }

    public BigDecimal getQtdSugerida() {
        return qtdSugerida;
    }

    public String getFotoCaminho() {
        return fotoCaminho;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public Long getCriadoPor() {
        return criadoPor;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
