package br.com.cadservice.estoque.peca;

import br.com.cadservice.estoque.fabricante.FabricanteRepository;
import br.com.cadservice.estoque.fornecedor.FornecedorRepository;
import br.com.cadservice.estoque.maquina.MaquinaRepository;
import br.com.cadservice.estoque.seguranca.UsuarioDetails;
import java.math.BigDecimal;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class PecaController {

    private final PecaRepository pecaRepository;
    private final PecaService pecaService;
    private final FabricanteRepository fabricanteRepository;
    private final FornecedorRepository fornecedorRepository;
    private final MaquinaRepository maquinaRepository;

    public PecaController(PecaRepository pecaRepository, PecaService pecaService,
            FabricanteRepository fabricanteRepository, FornecedorRepository fornecedorRepository,
            MaquinaRepository maquinaRepository) {
        this.pecaRepository = pecaRepository;
        this.pecaService = pecaService;
        this.fabricanteRepository = fabricanteRepository;
        this.fornecedorRepository = fornecedorRepository;
        this.maquinaRepository = maquinaRepository;
    }

    @GetMapping("/pecas")
    public String listar(Model model) {
        model.addAttribute("pecas", pecaRepository.findAll());
        model.addAttribute("fabricantesPorId", fabricanteRepository.findAll().stream()
                .collect(Collectors.toMap(f -> f.getId(), Function.identity())));
        adicionarListasDoFormulario(model);
        return "pecas";
    }

    @PostMapping("/pecas")
    public String criar(@RequestParam String nome,
            @RequestParam(required = false) String codigoBarras,
            @RequestParam(required = false) String partNumber,
            @RequestParam(required = false) String descricao,
            @RequestParam(required = false) String unidade,
            @RequestParam(required = false) Long fabricanteId,
            @RequestParam(required = false, defaultValue = "false") boolean controlaValidade,
            @RequestParam(required = false) BigDecimal pontoPedido,
            @RequestParam(required = false) BigDecimal qtdSugerida,
            @RequestParam(required = false) List<Long> fornecedorIds,
            @RequestParam(required = false) List<Long> maquinaIds,
            @AuthenticationPrincipal UsuarioDetails principal,
            Model model) {
        try {
            Peca criada = pecaService.cadastrar(nome, codigoBarras, partNumber, descricao, unidade, fabricanteId,
                    controlaValidade, pontoPedido, qtdSugerida, fornecedorIds, maquinaIds,
                    principal.getUsuario().getId());
            return "redirect:/pecas?criada=" + criada.getCodigoInterno();
        } catch (DataIntegrityViolationException e) {
            model.addAttribute("erro", "Não foi possível cadastrar: confira o código de barras (já pode estar em uso).");
            model.addAttribute("pecas", pecaRepository.findAll());
            model.addAttribute("fabricantesPorId", fabricanteRepository.findAll().stream()
                    .collect(Collectors.toMap(f -> f.getId(), Function.identity())));
            adicionarListasDoFormulario(model);
            return "pecas";
        }
    }

    private void adicionarListasDoFormulario(Model model) {
        model.addAttribute("fabricantes", fabricanteRepository.findByAtivoTrueOrderByNomeAsc());
        model.addAttribute("fornecedores", fornecedorRepository.findByAtivoTrueOrderByNomeAsc());
        model.addAttribute("maquinas", maquinaRepository.findByAtivoTrueOrderByNomeAsc());
    }
}
