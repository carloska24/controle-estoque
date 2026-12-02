package br.com.cadservice.estoque.fornecedor;

import java.util.List;
import org.springframework.data.repository.ListCrudRepository;

public interface FornecedorRepository extends ListCrudRepository<Fornecedor, Long> {

    List<Fornecedor> findByAtivoTrueOrderByNomeAsc();
}
