package br.com.cadservice.estoque.web;

import br.com.cadservice.estoque.alerta.AlertaService;
import br.com.cadservice.estoque.seguranca.UsuarioDetails;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Painel inicial: botoes grandes + alertas de reposicao e validade + ultimas movimentacoes. */
@Controller
public class HomeController {

    private static final int QTD_ULTIMAS_MOVIMENTACOES = 10;

    private final AlertaService alertaService;

    public HomeController(AlertaService alertaService) {
        this.alertaService = alertaService;
    }

    @GetMapping("/")
    public String home(@AuthenticationPrincipal UsuarioDetails principal, Model model) {
        model.addAttribute("nomeUsuario", principal.getUsuario().getNome());
        model.addAttribute("perfilUsuario", principal.getUsuario().getPerfil());
        model.addAttribute("reposicao", alertaService.reposicao());
        model.addAttribute("vencimentos", alertaService.vencimentos());
        model.addAttribute("ultimasMovimentacoes", alertaService.ultimasMovimentacoes(QTD_ULTIMAS_MOVIMENTACOES));
        return "home";
    }
}
