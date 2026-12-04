package br.com.cadservice.estoque.peca;

import br.com.cadservice.estoque.fabricante.Fabricante;
import br.com.cadservice.estoque.fabricante.FabricanteRepository;
import br.com.cadservice.estoque.foto.FotoService;
import br.com.cadservice.estoque.fornecedor.Fornecedor;
import br.com.cadservice.estoque.fornecedor.FornecedorRepository;
import br.com.cadservice.estoque.maquina.Maquina;
import br.com.cadservice.estoque.maquina.MaquinaRepository;
import br.com.cadservice.estoque.seguranca.UsuarioDetails;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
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
            @RequestParam(defaultValue = "1") int pagina,
            @RequestParam(required = false) String codigoBarras, Model model) {
        carregarLista(model, q, pagina);
        // Vindo de "Cadastrar peca com este codigo" (codigo lido que nao existia): o campo ja vem preenchido.
        if (codigoBarras != null && !codigoBarras.isBlank() && codigoBarras.trim().length() <= 60) {
            model.addAttribute("codigoBarrasInicial", codigoBarras.trim());
        }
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
            Peca criada = pecaService.cadastrar(nome, codigoBarras, partNumber, null, unidade, fabricanteId,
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

    // ------------------------------------------------------------------
    // Editar, excluir (ou desativar) e reativar -- so ADMIN (ver SecurityConfig: /pecas/**)
    // ------------------------------------------------------------------

    @GetMapping("/pecas/{id}/editar")
    public String editar(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        Peca peca = pecaRepository.findById(id).orElse(null);
        if (peca == null) {
            redirect.addFlashAttribute("avisoErro", "Peça não encontrada.");
            return "redirect:/pecas";
        }
        prepararEdicao(model, peca);
        return "peca-editar";
    }

    @PostMapping("/pecas/{id}/editar")
    public String salvarEdicao(@PathVariable Long id, @RequestParam String nome,
            @RequestParam(required = false) String codigoBarras,
            @RequestParam(required = false) String partNumber,
            @RequestParam(required = false) String unidade,
            @RequestParam(required = false) Long fabricanteId,
            @RequestParam(required = false, defaultValue = "false") boolean controlaValidade,
            @RequestParam(required = false) BigDecimal pontoPedido,
            @RequestParam(required = false) BigDecimal qtdSugerida,
            @RequestParam(required = false) List<Long> fornecedorIds,
            @RequestParam(required = false) List<Long> maquinaIds,
            @AuthenticationPrincipal UsuarioDetails principal, Model model, RedirectAttributes redirect) {
        try {
            Peca salva = pecaService.atualizar(id, nome, codigoBarras, partNumber, unidade, fabricanteId,
                    controlaValidade, pontoPedido, qtdSugerida, fornecedorIds, maquinaIds,
                    principal.getUsuario().getId());
            redirect.addFlashAttribute("avisoOk", "Peça " + salva.getCodigoInterno() + " atualizada.");
            return "redirect:/pecas";
        } catch (IllegalArgumentException e) {
            return erroNaEdicao(id, e.getMessage(), model, redirect);
        } catch (DataIntegrityViolationException e) {
            return erroNaEdicao(id, "Não foi possível salvar: confira o código de barras (já pode estar em uso).",
                    model, redirect);
        }
    }

    @PostMapping("/pecas/{id}/excluir")
    public String excluir(@PathVariable Long id, @AuthenticationPrincipal UsuarioDetails principal,
            RedirectAttributes redirect) {
        try {
            PecaService.ResultadoExclusao resultado = pecaService.excluir(id, principal.getUsuario().getId());
            redirect.addFlashAttribute("avisoOk", resultado == PecaService.ResultadoExclusao.EXCLUIDA
                    ? "Peça excluída."
                    : "A peça tem histórico, por isso foi apenas desativada (o histórico continua guardado). "
                            + "Dá para reativar quando quiser.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirect.addFlashAttribute("avisoErro", e.getMessage());
        }
        return "redirect:/pecas";
    }

    @PostMapping("/pecas/{id}/reativar")
    public String reativar(@PathVariable Long id, @AuthenticationPrincipal UsuarioDetails principal,
            RedirectAttributes redirect) {
        try {
            Peca peca = pecaService.reativar(id, principal.getUsuario().getId());
            redirect.addFlashAttribute("avisoOk", "Peça " + peca.getCodigoInterno() + " reativada.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("avisoErro", e.getMessage());
        }
        return "redirect:/pecas";
    }

    private String erroNaEdicao(Long id, String mensagem, Model model, RedirectAttributes redirect) {
        Peca peca = pecaRepository.findById(id).orElse(null);
        if (peca == null) {
            redirect.addFlashAttribute("avisoErro", "Peça não encontrada.");
            return "redirect:/pecas";
        }
        prepararEdicao(model, peca);
        model.addAttribute("erro", mensagem);
        return "peca-editar";
    }

    /**
     * Dados da tela de edicao. Alem dos itens ativos, mostra os ja ligados a peca mesmo que tenham sido
     * desativados depois: senao salvar a peca soltaria essas ligacoes sem ninguem perceber.
     */
    private void prepararEdicao(Model model, Peca peca) {
        List<Long> fornecedoresLigados = pecaService.idsLigados("peca_fornecedor", "fornecedor_id", peca.getId());
        List<Long> maquinasLigadas = pecaService.idsLigados("peca_maquina", "maquina_id", peca.getId());

        List<Fabricante> fabricantes = new ArrayList<>(fabricanteRepository.findByAtivoTrueOrderByNomeAsc());
        if (peca.getFabricanteId() != null && fabricantes.stream().noneMatch(f -> f.getId().equals(peca.getFabricanteId()))) {
            fabricanteRepository.findById(peca.getFabricanteId()).ifPresent(fabricantes::add);
        }
        List<Fornecedor> fornecedores = new ArrayList<>(fornecedorRepository.findByAtivoTrueOrderByNomeAsc());
        Set<Long> jaListados = new HashSet<>();
        fornecedores.forEach(f -> jaListados.add(f.getId()));
        fornecedorRepository.findAllById(fornecedoresLigados).forEach(f -> {
            if (jaListados.add(f.getId())) {
                fornecedores.add(f);
            }
        });
        List<Maquina> maquinas = new ArrayList<>(maquinaRepository.findByAtivoTrueOrderByNomeAsc());
        Set<Long> maquinasListadas = new HashSet<>();
        maquinas.forEach(m -> maquinasListadas.add(m.getId()));
        maquinaRepository.findAllById(maquinasLigadas).forEach(m -> {
            if (maquinasListadas.add(m.getId())) {
                maquinas.add(m);
            }
        });

        model.addAttribute("peca", peca);
        model.addAttribute("fabricantes", fabricantes);
        model.addAttribute("fornecedores", fornecedores);
        model.addAttribute("maquinas", maquinas);
        model.addAttribute("fornecedoresLigados", new HashSet<>(fornecedoresLigados));
        model.addAttribute("maquinasLigadas", new HashSet<>(maquinasLigadas));
        model.addAttribute("temHistorico", pecaService.temHistorico(peca.getId()));
    }

    private void adicionarListasDoFormulario(Model model) {
        model.addAttribute("fabricantes", fabricanteRepository.findByAtivoTrueOrderByNomeAsc());
        model.addAttribute("fornecedores", fornecedorRepository.findByAtivoTrueOrderByNomeAsc());
        model.addAttribute("maquinas", maquinaRepository.findByAtivoTrueOrderByNomeAsc());
    }
}
