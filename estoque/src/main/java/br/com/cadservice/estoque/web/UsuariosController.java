package br.com.cadservice.estoque.web;

import br.com.cadservice.estoque.seguranca.UsuarioDetails;
import br.com.cadservice.estoque.usuario.Perfil;
import br.com.cadservice.estoque.usuario.UsuarioRepository;
import br.com.cadservice.estoque.usuario.UsuarioService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Gestao de usuarios (so ADMIN, regra em SecurityConfig). As senhas
 * chegam pelo formulario e nunca sao devolvidas para a tela.
 */
@Controller
public class UsuariosController {

    private final UsuarioRepository usuarioRepository;
    private final UsuarioService usuarioService;

    public UsuariosController(UsuarioRepository usuarioRepository, UsuarioService usuarioService) {
        this.usuarioRepository = usuarioRepository;
        this.usuarioService = usuarioService;
    }

    @GetMapping("/usuarios")
    public String listar(Model model) {
        adicionarLista(model);
        return "usuarios";
    }

    @PostMapping("/usuarios")
    public String criar(@RequestParam String nome, @RequestParam String login,
            @RequestParam Perfil perfil, @RequestParam String senha, Model model) {
        try {
            usuarioService.criar(nome, login, perfil, senha);
            return "redirect:/usuarios?criado";
        } catch (IllegalArgumentException e) {
            return erro(model, e);
        }
    }

    @PostMapping("/usuarios/{id}/alternar-status")
    public String alternarStatus(@PathVariable Long id, @AuthenticationPrincipal UsuarioDetails principal,
            Model model) {
        try {
            usuarioService.alternarStatus(id, principal.getUsuario().getId());
            return "redirect:/usuarios";
        } catch (IllegalArgumentException e) {
            return erro(model, e);
        }
    }

    @PostMapping("/usuarios/{id}/senha")
    public String trocarSenha(@PathVariable Long id, @RequestParam String novaSenha, Model model) {
        try {
            usuarioService.trocarSenha(id, novaSenha);
            return "redirect:/usuarios?senhaAlterada";
        } catch (IllegalArgumentException e) {
            return erro(model, e);
        }
    }

    private String erro(Model model, IllegalArgumentException e) {
        model.addAttribute("erro", e.getMessage());
        adicionarLista(model);
        return "usuarios";
    }

    private void adicionarLista(Model model) {
        model.addAttribute("usuarios", usuarioRepository.findAllByOrderByNomeAsc());
        model.addAttribute("perfis", Perfil.values());
    }
}
