package br.com.cadservice.estoque.movimentacao;

import br.com.cadservice.estoque.seguranca.UsuarioDetails;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class DevolucaoController {

    private static final String SQL_PENDENTES = """
            SELECT * FROM (
                SELECT s.id, p.codigo_interno, p.nome, s.condicao, s.data_hora,
                       s.quantidade - COALESCE((
                           SELECT SUM(d.quantidade) FROM movimentacao d
                           WHERE d.tipo = 'DEVOLUCAO' AND d.saida_origem_id = s.id), 0) AS pendente
                FROM movimentacao s
                JOIN peca p ON p.id = s.peca_id
                WHERE s.tipo = 'SAIDA'
            ) t
            WHERE pendente > 0
            ORDER BY data_hora DESC
            LIMIT 50
            """;

    private final DevolucaoService devolucaoService;
    private final JdbcTemplate jdbcTemplate;

    public DevolucaoController(DevolucaoService devolucaoService, JdbcTemplate jdbcTemplate) {
        this.devolucaoService = devolucaoService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/devolucoes")
    public String formulario(Model model) {
        adicionarListas(model);
        return "devolucoes";
    }

    @PostMapping("/devolucoes")
    public String registrar(@RequestParam Long saidaOrigemId,
            @RequestParam BigDecimal quantidade,
            @AuthenticationPrincipal UsuarioDetails principal,
            Model model) {
        try {
            devolucaoService.registrar(saidaOrigemId, quantidade, principal.getUsuario().getId());
            return "redirect:/devolucoes?registrada";
        } catch (DataAccessException | IllegalArgumentException e) {
            model.addAttribute("erro", "Não foi possível registrar a devolução. Confira a quantidade pendente.");
            adicionarListas(model);
            return "devolucoes";
        }
    }

    private void adicionarListas(Model model) {
        List<SaidaPendente> pendentes = jdbcTemplate.query(SQL_PENDENTES,
                (rs, rowNum) -> new SaidaPendente(rs.getLong("id"), rs.getString("codigo_interno"),
                        rs.getString("nome"), rs.getString("condicao"), rs.getBigDecimal("pendente"),
                        rs.getTimestamp("data_hora").toInstant()));
        model.addAttribute("pendentes", pendentes);
    }
}
