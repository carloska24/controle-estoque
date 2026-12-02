package br.com.cadservice.estoque.movimentacao;

import br.com.cadservice.estoque.peca.PecaRepository;
import br.com.cadservice.estoque.posicao.PosicaoRepository;
import br.com.cadservice.estoque.seguranca.UsuarioDetails;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class EntradaController {

    private final EntradaService entradaService;
    private final PecaRepository pecaRepository;
    private final PosicaoRepository posicaoRepository;

    public EntradaController(EntradaService entradaService, PecaRepository pecaRepository,
            PosicaoRepository posicaoRepository) {
        this.entradaService = entradaService;
        this.pecaRepository = pecaRepository;
        this.posicaoRepository = posicaoRepository;
    }

    @GetMapping("/entradas")
    public String formulario(Model model) {
        adicionarListas(model);
        return "entradas";
    }

    @PostMapping("/entradas")
    public String registrar(@RequestParam Long pecaId,
            @RequestParam Long posicaoId,
            @RequestParam String condicao,
            @RequestParam BigDecimal quantidade,
            @RequestParam(required = false) String numeroLote,
            @RequestParam(required = false) LocalDate validade,
            @RequestParam(required = false) String notaFiscal,
            @AuthenticationPrincipal UsuarioDetails principal,
            Model model) {
        try {
            entradaService.registrar(pecaId, posicaoId, condicao, quantidade, numeroLote, validade, notaFiscal,
                    principal.getUsuario().getId());
            return "redirect:/entradas?registrada";
        } catch (DataAccessException e) {
            model.addAttribute("erro",
                    "Não foi possível registrar a entrada. Confira se a peça exige validade e se a quantidade é maior que zero.");
            adicionarListas(model);
            return "entradas";
        }
    }

    private void adicionarListas(Model model) {
        model.addAttribute("pecas", pecaRepository.findByAtivoTrueOrderByNomeAsc());
        model.addAttribute("posicoes", posicaoRepository.findByAtivoTrueOrderByCodigoAsc());
    }
}
