package br.com.cadservice.estoque.lote;

import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.query.Param;

public interface LoteRepository extends ListCrudRepository<Lote, Long> {

    // "IS NOT DISTINCT FROM" compara tratando NULL = NULL como igual
    // (diferente do operador normal "=", que nunca considera NULL igual
    // a nada) -- e exatamente a mesma regra do indice unico do lote.
    @Query("""
            SELECT * FROM lote
            WHERE peca_id = :pecaId
              AND numero_lote IS NOT DISTINCT FROM :numeroLote
              AND validade IS NOT DISTINCT FROM :validade
            """)
    Optional<Lote> buscarExistente(@Param("pecaId") Long pecaId, @Param("numeroLote") String numeroLote,
            @Param("validade") LocalDate validade);
}
