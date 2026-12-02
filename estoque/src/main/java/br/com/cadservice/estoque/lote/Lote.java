package br.com.cadservice.estoque.lote;

import java.time.Instant;
import java.time.LocalDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("lote")
public class Lote {

    @Id
    private Long id;
    private Long pecaId;
    private String numeroLote;
    private LocalDate validade;
    private String notaFiscal;
    private Instant criadoEm;

    public Lote() {
    }

    public Lote(Long pecaId, String numeroLote, LocalDate validade, String notaFiscal) {
        this.pecaId = pecaId;
        this.numeroLote = numeroLote;
        this.validade = validade;
        this.notaFiscal = notaFiscal;
        this.criadoEm = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Long getPecaId() {
        return pecaId;
    }

    public String getNumeroLote() {
        return numeroLote;
    }

    public LocalDate getValidade() {
        return validade;
    }

    public String getNotaFiscal() {
        return notaFiscal;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
