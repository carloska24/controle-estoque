package br.com.cadservice.estoque.peca;

import br.com.cadservice.estoque.fabricante.FabricanteRepository;
import br.com.cadservice.estoque.foto.FotoService;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class PecaController {

    private final PecaRepository pecaRepository;
    private final PecaService pecaService;
    private final FabricanteRepository fabricanteRepository;
    private final FornecedorRepository fornecedorRepository;
    private final MaquinaRepository maquinaRepository;
    private final FotoService fotoService;

    public PecaController(PecaRepository pecaRepository, PecaService pecaService,
            FabricanteRepository fabricanteRepository, FornecedorRepository fornecedorRepository,
            MaquinaRepository maquinaRepository, FotoService fotoService) {
        this.fotoService = fotoService;
        this.pecaRepository = pecaRepository;
        this.pecaService = pecaService;
        this.fabricanteRepository = fabricanteRepository;
        this.fornecedorRepository = fornecedorRepository;
        this.maquinaRepository = maquinaRepository;
    }

    /** Quantas pecas aparecem por pagina (a lista pode ter milhares). */
    static final int TAMANHO_PAGINA = 25;

    @GetMapping("/pecas")
    public String listar(@RequestParam(required = false) String q,
            @RequestParam(defaultValue = "1") int pagina, Model model) {
        carregarLista(model, q, pagina);
        adicionarListasDoFormulario(model);
        return "pecas";
    }

    /**
     * Poe no modelo so a pagina pedida da lista. Busca TAMANHO_PAGINA + 1 linhas:
     * se vier uma a mais, sabemos que existe "proxima pagina" sem precisar contar tudo.
     */
    private void carregarLista(Model model, String q, int pagina) {
        String texto = q == null ? "" : q.trim();
        int paginaSegura = Math.min(Math.max(pagina, 1), 100_000);
        // Escapa \ % _ para o texto digitado ser procurado "ao pe da letra".
        String padrao = "%" + texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        List<Peca> encontradas = pecaRepository.buscarPagina(padrao, TAMANHO_PAGINA + 1,
                (paginaSegura - 1) * TAMANHO_PAGINA);
        boolean temProxima = encontradas.size() > TAMANHO_PAGINA;
        model.addAttribute("pecas", temProxima ? encontradas.subList(0, TAMANHO_PAGINA) : encontradas);
        model.addAttribute("q", texto);
        model.addAttribute("pagina", paginaSegura);
        model.addAttribute("temProxima", temProxima);
        model.addAttribute("fabricantesPorId", fabricanteRepository.findAll().stream()
                .collect(Collectors.toMap(f -> f.getId(), Function.identity())));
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
            @RequestParam(required = false) MultipartFile foto,
            @AuthenticationPrincipal UsuarioDetails principal,
            Model model, RedirectAttributes redirect) {
        try {
            Peca criada = pecaService.cadastrar(nome, codigoBarras, partNumber, descricao, unidade, fabricanteId,
                    controlaValidade, pontoPedido, qtdSugerida, fornecedorIds, maquinaIds,
                    principal.getUsuario().getId());

            // A foto e opcional e vem DEPOIS de a peca estar gravada: se ela
            // for invalida, a peca fica cadastrada e so avisamos do problema.
            if (foto != null && !foto.isEmpty()) {
                try {
                    fotoService.salvar(criada.getId(), foto);
                } catch (IllegalArgumentException | IllegalStateException e) {
                    redirect.addFlashAttribute("fotoErro", "A peça foi cadastrada, mas a foto não foi salva: "
                            + e.getMessage());
                }
            }
            return "redirect:/pecas?criada=" + criada.getCodigoInterno();
        } catch (DataIntegrityViolationException e) {
            model.addAttribute("erro", "Não foi possível cadastrar: confira o código de barras (já pode estar em uso).");
            carregarLista(model, null, 1);
            adicionarListasDoFormulario(model);
            return "pecas";
        }
    }

    /** Adiciona ou troca a foto de uma peca ja cadastrada. */
    @PostMapping("/pecas/{id}/foto")
    public String enviarFoto(@PathVariable Long id, @RequestParam(required = false) MultipartFile foto,
            RedirectAttributes redirect) {
        try {
            fotoService.salvar(id, foto);
            redirect.addFlashAttribute("fotoOk", "Foto salva.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirect.addFlashAttribute("fotoErro", e.getMessage());
        }
        return "redirect:/pecas";
    }

    @PostMapping("/pecas/{id}/foto/remover")
    public String removerFoto(@PathVariable Long id, RedirectAttributes redirect) {
        fotoService.remover(id);
        redirect.addFlashAttribute("fotoOk", "Foto removida.");
        return "redirect:/pecas";
    }

    /**
     * Folha de etiquetas para imprimir: uma etiqueta por peca marcada
     * (ou uma so, pelo botao "Etiqueta" da linha). Limite de 100 por vez.
     */
    @GetMapping("/pecas/etiquetas")
    public String etiquetas(@RequestParam(required = false) List<Long> ids, Model model) {
        List<Long> escolhidos = ids == null ? List.of() : ids.stream().distinct().limit(100).toList();
        List<Peca> pecas = new java.util.ArrayList<>();
        pecaRepository.findAllById(escolhidos).forEach(pecas::add);
        pecas.sort(java.util.Comparator.comparing(Peca::getCodigoInterno));
        model.addAttribute("pecas", pecas);
        model.addAttribute("fabricantesPorId", fabricanteRepository.findAll().stream()
                .collect(Collectors.toMap(f -> f.getId(), Function.identity())));
        return "etiquetas";
    }

    private void adicionarListasDoFormulario(Model model) {
        model.addAttribute("fabricantes", fabricanteRepository.findByAtivoTrueOrderByNomeAsc());
        model.addAttribute("fornecedores", fornecedorRepository.findByAtivoTrueOrderByNomeAsc());
        model.addAttribute("maquinas", maquinaRepository.findByAtivoTrueOrderByNomeAsc());
    }
}
