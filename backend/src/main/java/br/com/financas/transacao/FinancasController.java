package br.com.financas.transacao;

import java.io.IOException;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import br.com.financas.categoria.Categoria;
import br.com.financas.extrato.ArquivoInvalidoException;
import br.com.financas.extrato.LeitorExtrato;

@RestController
@RequestMapping("/api")
public class FinancasController {

    /** erro é null quando o arquivo entrou. */
    public record ArquivoImportado(String arquivo, int novas, int repetidas, String ultimoMes, String erro) {
    }

    public record CategoriaInfo(Categoria codigo, String nome, Categoria.Tipo tipo) {
    }

    public record NovaCategoria(Categoria categoria) {
    }

    public record Identificacao(String anotacao, String pessoa, String fonte) {
    }

    public record Variavel(boolean variavel) {
    }

    public record Erro(String mensagem) {
    }

    private final ImportacaoService importacao;
    private final TransacaoService transacoes;

    public FinancasController(ImportacaoService importacao, TransacaoService transacoes) {
        this.importacao = importacao;
        this.transacoes = transacoes;
    }

    /** Um arquivo com problema não impede os outros de entrar. */
    @PostMapping("/importacoes")
    public List<ArquivoImportado> importar(@RequestParam("arquivos") List<MultipartFile> arquivos) throws IOException {
        List<ArquivoImportado> resultados = new ArrayList<>();
        for (MultipartFile arquivo : arquivos) {
            String nome = arquivo.getOriginalFilename();
            try {
                var r = importacao.importar(LeitorExtrato.ler(arquivo.getBytes()), Origem.ARQUIVO);
                resultados.add(new ArquivoImportado(nome, r.novas(), r.repetidas(), r.ultimoMes(), null));
            } catch (ArquivoInvalidoException e) {
                resultados.add(new ArquivoImportado(nome, 0, 0, null, e.getMessage()));
            }
        }
        return resultados;
    }

    @GetMapping("/categorias")
    public List<CategoriaInfo> categorias() {
        return Arrays.stream(Categoria.values()).map(c -> new CategoriaInfo(c, c.nome(), c.tipo())).toList();
    }

    @GetMapping("/resumo")
    public TransacaoService.Resumo resumo(@RequestParam(name = "mes", required = false) String mes) {
        return transacoes.resumir(mes == null ? null : YearMonth.parse(mes));
    }

    @GetMapping("/transacoes")
    public List<TransacaoService.Item> listar(@RequestParam("mes") String mes) {
        return transacoes.listar(YearMonth.parse(mes));
    }

    @PatchMapping("/transacoes/{id}/categoria")
    public TransacaoService.CategoriaMudada mudarCategoria(@PathVariable("id") Long id,
                                                           @RequestBody NovaCategoria nova) {
        return transacoes.mudarCategoria(id, nova.categoria());
    }

    @PatchMapping("/transacoes/{id}/identificacao")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void identificar(@PathVariable("id") Long id, @RequestBody Identificacao nova) {
        transacoes.identificar(id, nova.anotacao(), nova.pessoa(), nova.fonte());
    }

    @PatchMapping("/transacoes/{id}/variavel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void marcarVariavel(@PathVariable("id") Long id, @RequestBody Variavel nova) {
        transacoes.marcarVariavel(id, nova.variavel());
    }

    @GetMapping("/sugestoes")
    public TransacaoService.Sugestoes sugestoes() {
        return transacoes.sugestoes();
    }

    @PostMapping("/transacoes/{id}/aplicar-aos-iguais")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void aplicarAosIguais(@PathVariable("id") Long id) {
        transacoes.aplicarAosIguais(id);
    }

    @ExceptionHandler(NoSuchElementException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Erro naoEncontrado(NoSuchElementException e) {
        return new Erro(e.getMessage());
    }
}
