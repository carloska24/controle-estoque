package br.com.cadservice.estoque.peca;

import java.util.List;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.query.Param;

public interface PecaRepository extends ListCrudRepository<Peca, Long> {

    List<Peca> findByAtivoTrueOrderByNomeAsc();

    /**
     * Uma "pagina" da lista de pecas, ja filtrada pela busca.
     * LIMIT/OFFSET fazem o banco devolver so as linhas da pagina (e nao milhares).
     * {@code padrao} ja vem com os % do LIKE (ex.: "%resist%"); ILIKE ignora maiusculas.
     */
    @Query("""
            SELECT * FROM peca
            WHERE nome ILIKE :padrao ESCAPE '\\'
               OR codigo_interno ILIKE :padrao ESCAPE '\\'
               OR part_number ILIKE :padrao ESCAPE '\\'
               OR codigo_barras ILIKE :padrao ESCAPE '\\'
            ORDER BY nome, id
            LIMIT :limite OFFSET :deslocamento
            """)
    List<Peca> buscarPagina(@Param("padrao") String padrao, @Param("limite") int limite,
            @Param("deslocamento") int deslocamento);
}
