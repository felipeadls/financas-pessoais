package br.com.financas.pluggy;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SincronizacaoController {

    public record Resultado(int novas) {
    }

    public record Erro(String mensagem) {
    }

    private final SincronizacaoService sincronizacao;

    public SincronizacaoController(SincronizacaoService sincronizacao) {
        this.sincronizacao = sincronizacao;
    }

    @GetMapping("/api/sincronizacao")
    public SincronizacaoService.Situacao situacao() {
        return sincronizacao.situacao();
    }

    @PostMapping("/api/sincronizacao")
    public Resultado sincronizar() {
        return new Resultado(sincronizacao.sincronizar());
    }

    /**
     * Chamado uma vez por dia pela Vercel (vercel.json), sem login. É seguro porque não devolve dados,
     * não recebe parâmetros e só trabalha se a última tentativa tiver mais de 10 minutos.
     */
    @GetMapping("/api/agendamento/sincronizar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void agendada() {
        sincronizacao.sincronizarSeVencida();
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.BAD_GATEWAY)
    public Erro falhou(IllegalStateException e) {
        return new Erro(e.getMessage());
    }
}
