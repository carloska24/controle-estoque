package br.com.cadservice.estoque.foto;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/**
 * Se o arquivo passar do limite do application.yml (5 MB), o Spring recusa
 * ANTES de chamar o controller. Este tratador global transforma esse erro
 * numa volta para a lista de pecas com um aviso, em vez de uma pagina de erro.
 */
@ControllerAdvice
public class UploadExcecaoAdvice {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String arquivoGrandeDemais() {
        return "redirect:/pecas?fotoGrande";
    }
}
