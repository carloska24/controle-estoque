package br.com.cadservice.estoque.web;

import br.com.cadservice.estoque.seguranca.UsuarioDetails;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Coloca em TODAS as telas os dados de quem esta logado, para o menu do avatar
 * (iniciais, nome, login e perfil). Sem isso cada controller teria de repetir
 * este codigo. Na tela de login (ninguem logado) nao poe nada.
 */
@ControllerAdvice
public class UsuarioLogadoAdvice {

    @ModelAttribute
    public void usuarioLogado(Model model) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return;
        }
        String nome = auth.getName();
        // A lista de "authorities" tem outras coisas alem do perfil (o Spring Security 7
        // poe, por exemplo, FACTOR_PASSWORD): por isso filtramos so as que comecam com ROLE_.
        String perfil = auth.getAuthorities().stream()
                .map(a -> a.getAuthority())
                .filter(a -> a != null && a.startsWith("ROLE_"))
                .map(a -> a.substring("ROLE_".length()))
                .findFirst().orElse("");
        // Em producao o "principal" e o nosso UsuarioDetails (tem o nome completo).
        // Nos testes com @WithMockUser e um usuario simples: usa so o login.
        if (auth.getPrincipal() instanceof UsuarioDetails detalhes) {
            nome = detalhes.getUsuario().getNome();
            perfil = detalhes.getUsuario().getPerfil().name();
        }
        model.addAttribute("loginUsuario", auth.getName());
        model.addAttribute("nomeUsuario", nome);
        model.addAttribute("perfilUsuario", perfil);
        model.addAttribute("iniciaisUsuario", iniciais(nome));
    }

    /** "Joao Carlos Silva" vira "JS" (primeira letra do primeiro e do ultimo nome). */
    static String iniciais(String nome) {
        if (nome == null || nome.isBlank()) {
            return "?";
        }
        String[] partes = nome.trim().split("\\s+");
        String primeira = partes[0].substring(0, 1);
        String ultima = partes.length > 1 ? partes[partes.length - 1].substring(0, 1) : "";
        return (primeira + ultima).toUpperCase();
    }
}
