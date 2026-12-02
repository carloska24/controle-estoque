package br.com.cadservice.estoque.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Placeholder: o cadastro de usuarios de verdade ainda nao existe.
 * Essa rota ja existe agora so para comprovar a regra de acesso
 * "so ADMIN", que e configurada em SecurityConfig.
 */
@Controller
public class UsuariosController {

    @GetMapping("/usuarios")
    public String listar() {
        return "usuarios";
    }
}
