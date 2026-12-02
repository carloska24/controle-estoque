package br.com.cadservice.estoque.peca;

import java.util.List;
import org.springframework.data.repository.ListCrudRepository;

public interface PecaRepository extends ListCrudRepository<Peca, Long> {

    List<Peca> findByAtivoTrueOrderByNomeAsc();
}
