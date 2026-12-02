package br.com.cadservice.estoque.usuario;

import java.util.Optional;
import org.springframework.data.repository.CrudRepository;

/**
 * O Spring Data JDBC gera a implementacao disso sozinho: so declaramos
 * a "assinatura" do metodo e ele monta o SELECT correspondente.
 */
public interface UsuarioRepository extends CrudRepository<Usuario, Long> {

    Optional<Usuario> findByLogin(String login);
}
