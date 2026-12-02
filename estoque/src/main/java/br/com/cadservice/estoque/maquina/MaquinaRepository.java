package br.com.cadservice.estoque.maquina;

import java.util.List;
import org.springframework.data.repository.ListCrudRepository;

public interface MaquinaRepository extends ListCrudRepository<Maquina, Long> {

    List<Maquina> findByAtivoTrueOrderByNomeAsc();
}
