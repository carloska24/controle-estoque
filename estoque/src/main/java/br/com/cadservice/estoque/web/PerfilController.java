package br.com.cadservice.estoque.web;

import br.com.cadservice.estoque.seguranca.UsuarioDetails;
import br.com.cadservice.estoque.usuario.Usuario;
import br.com.cadservice.estoque.usuario.UsuarioService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * "Meu perfil": qualquer pessoa logada (ADMIN ou OPERADOR) ve os proprios dados
 * e altera nome, login e senha. O perfil so e mostrado; quem muda e um ADMIN
 * na tela de Usuarios.
 */
@Controller
public class PerfilController {

    private final UsuarioService usuarioService;
    // Guarda o login atualizado na sessao (senao a pessoa continuaria com o nome antigo ate sair).
    private final SecurityContextRepository repositorioDaSessao = new HttpSessionSecurityContextRepository();

    public PerfilController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @GetMapping("/perfil")
    public String ver(@AuthenticationPrincipal UsuarioDetails principal, Model model) {
        model.addAttribute("usuario", usuarioService.buscarPorId(principal.getUsuario().getId()));
        return "perfil";
    }

    @PostMapping("/perfil")
    public String salvarDados(@AuthenticationPrincipal UsuarioDetails principal,
            @RequestParam String nome, @RequestParam String login, Model model,
            HttpServletRequest request, HttpServletResponse response) {
        try {
            Usuario atualizado = usuarioService.atualizarMeusDados(principal.getUsuario().getId(), nome, login);
            atualizarSessao(atualizado, request, response);
            return "redirect:/perfil?dadosSalvos";
        } catch (IllegalArgumentException e) {
            return erro(principal, model, "erroDados", e);
        }
    }

    @PostMapping("/perfil/senha")
    public String trocarSenha(@AuthenticationPrincipal UsuarioDetails principal,
            @RequestParam String senhaAtual, @RequestParam String novaSenha,
            @RequestParam String confirmacao, Model model) {
        try {
            usuarioService.trocarMinhaSenha(principal.getUsuario().getId(), senhaAtual, novaSenha, confirmacao);
            return "redirect:/perfil?senhaAlterada";
        } catch (IllegalArgumentException e) {
            return erro(principal, model, "erroSenha", e);
        }
    }

    private String erro(UsuarioDetails principal, Model model, String campo, IllegalArgumentException e) {
        model.addAttribute(campo, e.getMessage());
        model.addAttribute("usuario", usuarioService.buscarPorId(principal.getUsuario().getId()));
        return "perfil";
    }

    /** Troca o "cracha" da sessao pelo usuario com nome/login novos, sem precisar entrar de novo. */
    private void atualizarSessao(Usuario usuario, HttpServletRequest request, HttpServletResponse response) {
        UsuarioDetails novo = new UsuarioDetails(usuario);
        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(new UsernamePasswordAuthenticationToken(novo, null, novo.getAuthorities()));
        SecurityContextHolder.setContext(contexto);
        repositorioDaSessao.saveContext(contexto, request, response);
    }
}
