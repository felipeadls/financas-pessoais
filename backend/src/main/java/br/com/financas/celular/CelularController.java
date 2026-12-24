package br.com.financas.celular;

import java.util.NoSuchElementException;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CelularController {

    public record Compra(String chave, String valor, String loja) {
    }

    public record NovoLancamento(String valor, String nome, CelularService.Meio meio) {
    }

    public record ChaveNova(String chave) {
    }

    public record Mensagem(String mensagem) {
    }

    private final CelularService celular;

    public CelularController(CelularService celular) {
        this.celular = celular;
    }

    /** Chamado pelo app Atalhos, sem login: a chave só permite acrescentar compras, nunca ler. */
    @PostMapping("/api/celular/compras")
    public Mensagem comprar(@RequestBody Compra compra) {
        return new Mensagem(celular.compraDoApplePay(compra.chave(), compra.valor(), compra.loja()));
    }

    @GetMapping("/api/celular/chave")
    public CelularService.Situacao situacao() {
        return celular.situacao();
    }

    @PostMapping("/api/celular/chave")
    public ChaveNova criarChave() {
        return new ChaveNova(celular.criarChave());
    }

    @DeleteMapping("/api/celular/chave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desligar() {
        celular.desligar();
    }

    @PostMapping("/api/celular/lancamentos")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void lancar(@RequestBody NovoLancamento novo) {
        celular.lancar(novo.valor(), novo.nome(), novo.meio());
    }

    @DeleteMapping("/api/celular/lancamentos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(@PathVariable("id") Long id) {
        celular.remover(id);
    }

    @ExceptionHandler(ChaveRecusadaException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public Mensagem chaveRecusada(ChaveRecusadaException e) {
        return new Mensagem(e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Mensagem invalido(IllegalArgumentException e) {
        return new Mensagem(e.getMessage());
    }

    @ExceptionHandler(NoSuchElementException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Mensagem naoEncontrado(NoSuchElementException e) {
        return new Mensagem(e.getMessage());
    }
}
