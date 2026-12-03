package br.com.cadservice.estoque.alerta;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * @ControllerAdvice = codigo que vale para TODOS os controllers.
 * O metodo marcado com @ModelAttribute roda antes de cada pagina e
 * coloca "totalAlertas" no Model. Assim a navbar (que aparece em
 * todas as telas) sempre tem o numero, sem repetir codigo em cada
 * controller.
 */
@ControllerAdvice
public class AlertaControllerAdvice {

    private final AlertaService alertaService;

    public AlertaControllerAdvice(AlertaService alertaService) {
        this.alertaService = alertaService;
    }

    @ModelAttribute("totalAlertas")
    public Integer totalAlertas() {
        // Na tela de login ninguem esta logado: nao consulta o banco.
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return alertaService.totalAlertas();
    }
}
