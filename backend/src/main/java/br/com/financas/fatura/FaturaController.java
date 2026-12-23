package br.com.financas.fatura;

import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class FaturaController {

    public record Erro(String mensagem) {
    }

    private final FaturaService faturas;

    public FaturaController(FaturaService faturas) {
        this.faturas = faturas;
    }

    @GetMapping("/api/faturas")
    public FaturaService.Painel painel() {
        return faturas.painel();
    }

    @GetMapping("/api/faturas/{mes}")
    public List<FaturaService.ItemDaFatura> itens(@PathVariable("mes") String mes) {
        return faturas.itens(mes);
    }

    @ExceptionHandler(NoSuchElementException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Erro naoEncontrada(NoSuchElementException e) {
        return new Erro(e.getMessage());
    }
}
