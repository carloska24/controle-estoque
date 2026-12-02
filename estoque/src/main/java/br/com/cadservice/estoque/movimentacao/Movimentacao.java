package br.com.cadservice.estoque.movimentacao;

import java.math.BigDecimal;
import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("movimentacao")
public class Movimentacao {

    @Id
    private Long id;
    private Long pecaId;
    private Long loteId;
    private Long posicaoId;
    private String tipo;
    private String condicao;
    private BigDecimal quantidade;
    private Long maquinaId;
    private String motivo;
    private String observacao;
    private Long usuarioId;
    private Long autorizadoPor;
    private Long saidaOrigemId;
    private Instant dataHora;

    public Movimentacao() {
    }

    public static Movimentacao entrada(Long pecaId, Long loteId, Long posicaoId, String condicao,
            BigDecimal quantidade, Long usuarioId) {
        Movimentacao m = new Movimentacao();
        m.pecaId = pecaId;
        m.loteId = loteId;
        m.posicaoId = posicaoId;
        m.tipo = "ENTRADA";
        m.condicao = condicao;
        m.quantidade = quantidade;
        m.usuarioId = usuarioId;
        m.dataHora = Instant.now();
        return m;
    }

    public static Movimentacao saida(Long pecaId, Long loteId, Long posicaoId, String condicao,
            BigDecimal quantidade, Long maquinaId, String motivo, Long usuarioId, Long autorizadoPor) {
        Movimentacao m = new Movimentacao();
        m.pecaId = pecaId;
        m.loteId = loteId;
        m.posicaoId = posicaoId;
        m.tipo = "SAIDA";
        m.condicao = condicao;
        m.quantidade = quantidade;
        m.maquinaId = maquinaId;
        m.motivo = motivo;
        m.usuarioId = usuarioId;
        m.autorizadoPor = autorizadoPor;
        m.dataHora = Instant.now();
        return m;
    }

    public static Movimentacao devolucao(Movimentacao origem, BigDecimal quantidade, Long usuarioId) {
        Movimentacao m = new Movimentacao();
        m.pecaId = origem.pecaId;
        m.loteId = origem.loteId;
        m.posicaoId = origem.posicaoId;
        m.tipo = "DEVOLUCAO";
        m.condicao = origem.condicao;
        m.quantidade = quantidade;
        m.usuarioId = usuarioId;
        m.saidaOrigemId = origem.id;
        m.dataHora = Instant.now();
        return m;
    }

    public Long getId() {
        return id;
    }

    public Long getPecaId() {
        return pecaId;
    }

    public Long getLoteId() {
        return loteId;
    }

    public Long getPosicaoId() {
        return posicaoId;
    }

    public String getTipo() {
        return tipo;
    }

    public String getCondicao() {
        return condicao;
    }

    public BigDecimal getQuantidade() {
        return quantidade;
    }

    public Long getMaquinaId() {
        return maquinaId;
    }

    public String getMotivo() {
        return motivo;
    }

    public String getObservacao() {
        return observacao;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public Long getAutorizadoPor() {
        return autorizadoPor;
    }

    public Long getSaidaOrigemId() {
        return saidaOrigemId;
    }

    public Instant getDataHora() {
        return dataHora;
    }
}
