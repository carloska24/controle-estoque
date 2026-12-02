package br.com.cadservice.estoque.web;

import br.com.cadservice.estoque.seguranca.UsuarioDetails;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    @GetMapping("/")
    public String home(@AuthenticationPrincipal UsuarioDetails principal, Model model) {
        model.addAttribute("nomeUsuario", principal.getUsuario().getNome());
        model.addAttribute("perfilUsuario", principal.getUsuario().getPerfil());
        return "home";
    }
}
