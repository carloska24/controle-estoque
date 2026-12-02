package br.com.cadservice.estoque.movimentacao;

import br.com.cadservice.estoque.maquina.MaquinaRepository;
import br.com.cadservice.estoque.peca.PecaRepository;
import br.com.cadservice.estoque.seguranca.UsuarioDetails;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class RetiradaController {

    private static final List<String> MOTIVOS = List.of("CORRETIVA", "PREVENTIVA", "VENCIMENTO", "OUTROS");

    private final RetiradaService retiradaService;
    private final AutorizacaoAdminService autorizacaoAdminService;
    private final PecaRepository pecaRepository;
    private final MaquinaRepository maquinaRepository;
    private final JdbcTemplate jdbcTemplate;

    public RetiradaController(RetiradaService retiradaService, AutorizacaoAdminService autorizacaoAdminService,
            PecaRepository pecaRepository, MaquinaRepository maquinaRepository, JdbcTemplate jdbcTemplate) {
        this.retiradaService = retiradaService;
        this.autorizacaoAdminService = autorizacaoAdminService;
        this.pecaRepository = pecaRepository;
        this.maquinaRepository = maquinaRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/retiradas")
    public String formulario(Model model) {
        adicionarListas(model);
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
            model.addAttribute("erro", e.getMessage());
            adicionarListas(model);
            return "retiradas";
        } catch (DataAccessException e) {
            model.addAttribute("erro", "Não foi possível registrar a retirada. Confira o saldo disponível.");
            adicionarListas(model);
            return "retiradas";
        }
    }

    private void adicionarListas(Model model) {
        model.addAttribute("pecas", pecaRepository.findByAtivoTrueOrderByNomeAsc());
        model.addAttribute("maquinas", maquinaRepository.findByAtivoTrueOrderByNomeAsc());
        model.addAttribute("motivos", MOTIVOS);

        Map<Long, BigDecimal> saldoPorPeca = new HashMap<>();
        jdbcTemplate.query("SELECT peca_id, saldo_disponivel FROM v_saldo_peca", rs -> {
            saldoPorPeca.put(rs.getLong("peca_id"), rs.getBigDecimal("saldo_disponivel"));
        });
        model.addAttribute("saldoPorPeca", saldoPorPeca);
    }
}
