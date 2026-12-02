package br.com.cadservice.estoque.fabricante;

import java.util.List;
import org.springframework.data.repository.ListCrudRepository;

public interface FabricanteRepository extends ListCrudRepository<Fabricante, Long> {

    List<Fabricante> findByAtivoTrueOrderByNomeAsc();
}
