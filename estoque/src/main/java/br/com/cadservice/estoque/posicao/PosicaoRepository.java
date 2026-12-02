package br.com.cadservice.estoque.posicao;

import java.util.List;
import org.springframework.data.repository.ListCrudRepository;

public interface PosicaoRepository extends ListCrudRepository<Posicao, Long> {

    List<Posicao> findByAtivoTrueOrderByCodigoAsc();
}
