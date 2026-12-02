package br.com.cadservice.estoque.fornecedor;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class FornecedorController {

    private final FornecedorRepository fornecedorRepository;

    public FornecedorController(FornecedorRepository fornecedorRepository) {
        this.fornecedorRepository = fornecedorRepository;
    }

    @GetMapping("/fornecedores")
    public String listar(Model model) {
        model.addAttribute("fornecedores", fornecedorRepository.findAll());
        return "fornecedores";
    }

    @PostMapping("/fornecedores")
    public String criar(@RequestParam String nome, @RequestParam(required = false) String contato, Model model) {
        try {
            fornecedorRepository.save(new Fornecedor(nome, contato));
        } catch (DataIntegrityViolationException e) {
            model.addAttribute("erro", "Já existe um fornecedor com esse nome.");
            model.addAttribute("fornecedores", fornecedorRepository.findAll());
            return "fornecedores";
        }
        return "redirect:/fornecedores";
    }

    @PostMapping("/fornecedores/{id}/alternar-status")
    public String alternarStatus(@PathVariable Long id) {
        fornecedorRepository.findById(id).ifPresent(fornecedor -> {
            fornecedor.setAtivo(!fornecedor.isAtivo());
            fornecedorRepository.save(fornecedor);
        });
        return "redirect:/fornecedores";
    }
}
