package br.com.cadservice.estoque.movimentacao;

import br.com.cadservice.estoque.maquina.MaquinaRepository;
import br.com.cadservice.estoque.pesquisa.PecaResultado;
import br.com.cadservice.estoque.pesquisa.PesquisaService;
import br.com.cadservice.estoque.seguranca.UsuarioDetails;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Fluxo da retirada: 1) le/digita o codigo (GET, o leitor USB ja envia
 * Enter sozinho); 2) a peca fica escolhida e a tela mostra saldo e
 * sugestao PEPS; 3) informa quantidade, maquina e motivo (POST).
 */
@Controller
public class RetiradaController {

    private static final List<String> MOTIVOS = List.of("CORRETIVA", "PREVENTIVA", "VENCIMENTO", "OUTROS");

    private final RetiradaService retiradaService;
    private final AutorizacaoAdminService autorizacaoAdminService;
    private final PesquisaService pesquisaService;
    private final MaquinaRepository maquinaRepository;

    public RetiradaController(RetiradaService retiradaService, AutorizacaoAdminService autorizacaoAdminService,
            PesquisaService pesquisaService, MaquinaRepository maquinaRepository) {
        this.retiradaService = retiradaService;
        this.autorizacaoAdminService = autorizacaoAdminService;
        this.pesquisaService = pesquisaService;
        this.maquinaRepository = maquinaRepository;
    }

    @GetMapping("/retiradas")
    public String formulario(@RequestParam(required = false) String codigo,
            @RequestParam(required = false) Long pecaId, Model model) {
        model.addAttribute("codigo", codigo);
        PecaResultado selecionada = null;

        if (pecaId != null) {
            selecionada = pesquisaService.buscarPorId(pecaId).orElse(null);
        } else if (codigo != null && !codigo.isBlank()) {
            List<PecaResultado> encontradas = pesquisaService.localizarParaRetirada(codigo);
            if (encontradas.size() == 1) {
                selecionada = encontradas.get(0);
            } else if (encontradas.isEmpty()) {
                model.addAttribute("erro", "Peça não encontrada para o código \"" + codigo.trim() + "\".");
                if (PesquisaService.pareceCodigoDeBarras(codigo)) {
                    // A tela oferece (so para ADMIN) abrir o cadastro com este codigo ja preenchido.
                    model.addAttribute("codigoNaoEncontrado", codigo.trim());
                }
            } else {
                model.addAttribute("opcoes", encontradas);
            }
        }

        adicionarDados(model, selecionada);
        return "retiradas";
    }

    @PostMapping("/retiradas")
    public String registrar(@RequestParam Long pecaId,
            @RequestParam String condicao,
            @RequestParam BigDecimal quantidade,
            @RequestParam Long maquinaId,
            @RequestParam String motivo,
            @RequestParam(required = false) String adminLogin,
            @RequestParam(required = false) String adminSenha,
            @AuthenticationPrincipal UsuarioDetails principal,
            Model model) {
        try {
            Long autorizadoPor = null;
            if ("USADA".equals(condicao)) {
                autorizadoPor = autorizacaoAdminService.autorizar(principal, adminLogin, adminSenha);
            }
            retiradaService.registrar(pecaId, condicao, quantidade, maquinaId, motivo,
                    principal.getUsuario().getId(), autorizadoPor);
            return "redirect:/retiradas?registrada";
        } catch (AutorizacaoNecessariaException | SaldoInsuficienteException | IllegalArgumentException e) {
            return erro(model, pecaId, e.getMessage());
        } catch (DataAccessException e) {
            return erro(model, pecaId, "Não foi possível registrar a retirada. Confira o saldo disponível.");
        }
    }

    private String erro(Model model, Long pecaId, String mensagem) {
        model.addAttribute("erro", mensagem);
        adicionarDados(model, pesquisaService.buscarPorId(pecaId).orElse(null));
        return "retiradas";
    }

    private void adicionarDados(Model model, PecaResultado selecionada) {
        model.addAttribute("selecionada", selecionada);
        model.addAttribute("sugestoes", selecionada == null ? List.of()
                : pesquisaService.sugestoesPeps(selecionada.pecaId()));
        model.addAttribute("vencidos", selecionada == null ? List.of()
                : pesquisaService.lotesVencidos(selecionada.pecaId()));
        model.addAttribute("maquinas", maquinaRepository.findByAtivoTrueOrderByNomeAsc());
        model.addAttribute("motivos", MOTIVOS);
    }
}
