package br.com.cadservice.estoque.fabricante;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class FabricanteController {

    private final FabricanteRepository fabricanteRepository;

    public FabricanteController(FabricanteRepository fabricanteRepository) {
        this.fabricanteRepository = fabricanteRepository;
    }

    @GetMapping("/fabricantes")
    public String listar(Model model) {
        model.addAttribute("fabricantes", fabricanteRepository.findAll());
        return "fabricantes";
    }

    @PostMapping("/fabricantes")
    public String criar(@RequestParam String nome, Model model) {
        try {
            fabricanteRepository.save(new Fabricante(nome));
        } catch (DataIntegrityViolationException e) {
            model.addAttribute("erro", "Já existe um fabricante com esse nome.");
            model.addAttribute("fabricantes", fabricanteRepository.findAll());
            return "fabricantes";
        }
        return "redirect:/fabricantes";
    }

    @PostMapping("/fabricantes/{id}/alternar-status")
    public String alternarStatus(@PathVariable Long id) {
        fabricanteRepository.findById(id).ifPresent(fabricante -> {
            fabricante.setAtivo(!fabricante.isAtivo());
            fabricanteRepository.save(fabricante);
        });
        return "redirect:/fabricantes";
    }
}
