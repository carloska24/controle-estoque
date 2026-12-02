package br.com.cadservice.estoque.posicao;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class PosicaoController {

    private final PosicaoRepository posicaoRepository;

    public PosicaoController(PosicaoRepository posicaoRepository) {
        this.posicaoRepository = posicaoRepository;
    }

    @GetMapping("/posicoes")
    public String listar(Model model) {
        model.addAttribute("posicoes", posicaoRepository.findAll());
        return "posicoes";
    }

    @PostMapping("/posicoes")
    public String criar(@RequestParam String armario, @RequestParam String prateleira,
            @RequestParam String gaveta, Model model) {
        try {
            posicaoRepository.save(new Posicao(armario, prateleira, gaveta));
        } catch (DataIntegrityViolationException e) {
            model.addAttribute("erro", "Essa posição (armário-prateleira-gaveta) já existe.");
            model.addAttribute("posicoes", posicaoRepository.findAll());
            return "posicoes";
        }
        return "redirect:/posicoes";
    }

    @PostMapping("/posicoes/{id}/alternar-status")
    public String alternarStatus(@PathVariable Long id) {
        posicaoRepository.findById(id).ifPresent(posicao -> {
            posicao.setAtivo(!posicao.isAtivo());
            posicaoRepository.save(posicao);
        });
        return "redirect:/posicoes";
    }
}
