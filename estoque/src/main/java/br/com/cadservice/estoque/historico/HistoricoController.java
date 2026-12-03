package br.com.cadservice.estoque.historico;

import br.com.cadservice.estoque.maquina.Maquina;
import br.com.cadservice.estoque.maquina.MaquinaRepository;
import br.com.cadservice.estoque.usuario.UsuarioRepository;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Historico so de leitura (GET): ADMIN e OPERADOR podem consultar. Nao
 * existe rota para editar ou apagar -- o historico e imutavel.
 */
@Controller
public class HistoricoController {

    private final HistoricoService historicoService;
    private final UsuarioRepository usuarioRepository;
    private final MaquinaRepository maquinaRepository;

    public HistoricoController(HistoricoService historicoService, UsuarioRepository usuarioRepository,
            MaquinaRepository maquinaRepository) {
        this.historicoService = historicoService;
        this.usuarioRepository = usuarioRepository;
        this.maquinaRepository = maquinaRepository;
    }

    @GetMapping("/historico")
    public String historico(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @RequestParam(required = false) String peca,
            @RequestParam(required = false) String tipo,
            @RequestParam(required = false) String condicao,
            @RequestParam(required = false) Long usuarioId,
            @RequestParam(required = false) Long maquinaId,
            @RequestParam(required = false, defaultValue = "0") int pagina,
            Model model) {

        model.addAttribute("pagina", historicoService.buscar(de, ate, peca, tipo, condicao, usuarioId, maquinaId,
                pagina));
        model.addAttribute("de", de);
        model.addAttribute("ate", ate);
        model.addAttribute("peca", peca);
        model.addAttribute("tipo", tipo);
        model.addAttribute("condicao", condicao);
        model.addAttribute("usuarioId", usuarioId);
        model.addAttribute("maquinaId", maquinaId);
        model.addAttribute("usuarios", usuarioRepository.findAllByOrderByNomeAsc());
        // Todas as maquinas (ate as inativas): movimentacoes antigas podem citar uma.
        List<Maquina> maquinas = new java.util.ArrayList<>();
        maquinaRepository.findAll().forEach(maquinas::add);
        maquinas.sort(Comparator.comparing(Maquina::getNome, String.CASE_INSENSITIVE_ORDER));
        model.addAttribute("maquinas", maquinas);
        return "historico";
    }
}
