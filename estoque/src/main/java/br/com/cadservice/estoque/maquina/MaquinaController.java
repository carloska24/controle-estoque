package br.com.cadservice.estoque.maquina;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class MaquinaController {

    private final MaquinaRepository maquinaRepository;

    public MaquinaController(MaquinaRepository maquinaRepository) {
        this.maquinaRepository = maquinaRepository;
    }

    @GetMapping("/maquinas")
    public String listar(Model model) {
        model.addAttribute("maquinas", maquinaRepository.findAll());
        return "maquinas";
    }

    @PostMapping("/maquinas")
    public String criar(@RequestParam String nome, @RequestParam(required = false) String modelo,
            @RequestParam(required = false) String linha, Model model) {
        try {
            maquinaRepository.save(new Maquina(nome, modelo, linha));
        } catch (DataIntegrityViolationException e) {
            model.addAttribute("erro", "Já existe uma máquina com esse nome.");
            model.addAttribute("maquinas", maquinaRepository.findAll());
            return "maquinas";
        }
        return "redirect:/maquinas";
    }

    @PostMapping("/maquinas/{id}/alternar-status")
    public String alternarStatus(@PathVariable Long id) {
        maquinaRepository.findById(id).ifPresent(maquina -> {
            maquina.setAtivo(!maquina.isAtivo());
            maquinaRepository.save(maquina);
        });
        return "redirect:/maquinas";
    }
}
