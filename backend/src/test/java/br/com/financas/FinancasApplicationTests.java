package br.com.financas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import br.com.financas.extrato.Conta;
import br.com.financas.extrato.Lancamento;
import br.com.financas.transacao.ImportacaoService;
import br.com.financas.transacao.Origem;

/** Sobe a aplicação inteira com um banco em memória e a usa como o navegador usaria. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "spring.datasource.url=jdbc:h2:mem:teste")
class FinancasApplicationTests {

    private static final String JSON = "application/json";
    private static final String FORMULARIO = "application/x-www-form-urlencoded";

    @Value("${local.server.port}")
    private int porta;

    @Autowired
    private ImportacaoService importacao;

    private final HttpClient navegador = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();

    private HttpResponse<String> pedir(String metodo, String caminho, String tipo, String corpo) throws Exception {
        var pedido = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + porta + caminho))
            .method(metodo, corpo == null ? BodyPublishers.noBody() : BodyPublishers.ofString(corpo));
        if (tipo != null) {
            pedido.header("Content-Type", tipo);
        }
        return navegador.send(pedido.build(), BodyHandlers.ofString());
    }

    private static Lancamento compra(String data, String valor, String descricao) {
        return new Lancamento(Conta.CARTAO_CREDITO, LocalDate.parse(data), new BigDecimal(valor), descricao, null);
    }

    @Test
    void doCadastroAoResumo() throws Exception {
        assertEquals(200, pedir("GET", "/", null, null).statusCode());
        assertEquals(401, pedir("GET", "/api/resumo", null, null).statusCode());
        assertEquals("{\"aberto\":true}", pedir("GET", "/api/cadastro", null, null).body());

        String cadastro = "{\"email\":\"Dono@exemplo.com\",\"senha\":\"%s\"}";
        assertEquals(400, pedir("POST", "/api/cadastro", JSON, cadastro.formatted("curta")).statusCode());
        assertEquals(204, pedir("POST", "/api/cadastro", JSON, cadastro.formatted("senha-de-teste")).statusCode());
        assertEquals(400, pedir("POST", "/api/cadastro", JSON, cadastro.formatted("outra-senha-1")).statusCode());
        assertEquals("{\"aberto\":false}", pedir("GET", "/api/cadastro", null, null).body());

        assertEquals(401, pedir("POST", "/api/login", FORMULARIO,
            "username=dono@exemplo.com&password=outra-senha-1").statusCode());
        assertEquals(204, pedir("POST", "/api/login", FORMULARIO,
            "username=dono@exemplo.com&password=senha-de-teste").statusCode());

        String envio = "--limite\r\nContent-Disposition: form-data; name=\"arquivos\"; filename=\"fatura.csv\"\r\n"
            + "Content-Type: text/csv\r\n\r\n"
            + "date,title,amount\n2026-12-03,Ifood,52.30\n2026-12-04,Uber *Trip,20.00\n2026-12-05,Ifood,10.00\n"
            + "\r\n--limite--\r\n";
        String multipart = "multipart/form-data; boundary=limite";
        assertTrue(pedir("POST", "/api/importacoes", multipart, envio).body().contains("\"novas\":3,\"repetidas\":0"));
        assertTrue(pedir("POST", "/api/importacoes", multipart, envio).body().contains("\"novas\":0,\"repetidas\":3"));

        String resumo = pedir("GET", "/api/resumo", null, null).body();
        assertTrue(resumo.contains("\"mes\":\"2026-12\""), resumo);
        assertTrue(resumo.contains("\"gastos\":82.30"), resumo);

        String lista = pedir("GET", "/api/transacoes?mes=2026-12", null, null).body();
        assertTrue(lista.contains("\"data\":\"2026-12-05\""), lista);
        String id = lista.replaceFirst("(?s).*?\"id\":(\\d+).*", "$1"); // o mais recente: Ifood do dia 5
        assertEquals("{\"iguais\":1}", pedir("PATCH", "/api/transacoes/" + id + "/categoria", JSON,
            "{\"categoria\":\"LAZER\"}").body());
        assertEquals(204, pedir("POST", "/api/transacoes/" + id + "/aplicar-aos-iguais", null, null).statusCode());
        assertTrue(pedir("GET", "/api/resumo?mes=2026-12", null, null).body()
            .contains("{\"categoria\":\"LAZER\",\"total\":62.30}"));

        // A mesma compra vinda da Pluggy, com outra descrição, não entra de novo
        var daPluggy = importacao.importar(List.of(
            compra("2026-12-03", "-52.30", "IFOOD *RESTAURANTE"),
            compra("2026-12-03", "-52.30", "IFOOD *RESTAURANTE"),
            compra("2026-12-06", "-7.00", "Padaria")), Origem.PLUGGY);
        assertEquals(2, daPluggy.novas());
        assertEquals("{\"configurada\":false,\"sucessoEm\":null,\"vencida\":true}",
            pedir("GET", "/api/sincronizacao", null, null).body());

        // Um Pix já gravado como gasto sai do total quando o banco informa que foi para a mesma pessoa
        var pix = new Lancamento(Conta.CONTA_CORRENTE, LocalDate.parse("2026-12-07"), new BigDecimal("-5000.00"),
            "Pix enviado", null);
        importacao.importar(List.of(pix), Origem.PLUGGY);
        assertTrue(pedir("GET", "/api/resumo", null, null).body().contains("\"categoria\":\"PIX\",\"total\":5000.00"));
        importacao.importar(List.of(new Lancamento(pix.conta(), pix.data(), pix.valor(), pix.descricao(), null, true)),
            Origem.PLUGGY);
        assertFalse(pedir("GET", "/api/resumo", null, null).body().contains("\"PIX\""));

        // Compra em fatura aberta entra; confirmada com outra data, substitui a pendente e herda a categoria
        var pendente = new Lancamento(Conta.CARTAO_CREDITO, LocalDate.parse("2026-12-10"), new BigDecimal("-33.00"),
            "Loja X", null, false, true, null, null);
        importacao.importar(List.of(pendente), Origem.PLUGGY);
        String comPendente = pedir("GET", "/api/transacoes?mes=2026-12", null, null).body();
        assertTrue(comPendente.contains("\"pendente\":true"), comPendente);
        String idPendente = comPendente.replaceFirst("(?s).*?\"id\":(\\d+).*", "$1"); // o mais recente
        pedir("PATCH", "/api/transacoes/" + idPendente + "/categoria", JSON, "{\"categoria\":\"SAUDE\"}");
        importacao.importar(List.of(compra("2026-12-01", "-1.00", "Outra"), compra("2026-12-11", "-33.00", "LOJA X SP")),
            Origem.PLUGGY);
        String confirmada = pedir("GET", "/api/transacoes?mes=2026-12", null, null).body();
        assertFalse(confirmada.contains("\"pendente\":true"), confirmada);
        assertTrue(pedir("GET", "/api/resumo", null, null).body().contains("{\"categoria\":\"SAUDE\",\"total\":33.00}"));
        assertEquals("{\"restante\":0,\"compras\":[],\"proximosMeses\":[]}",
            pedir("GET", "/api/parcelamentos", null, null).body());
        assertEquals("[]", pedir("GET", "/api/cartoes", null, null).body());

        assertEquals(204, pedir("POST", "/api/logout", null, null).statusCode());
        assertEquals(401, pedir("GET", "/api/resumo", null, null).statusCode());

        assertEquals(204, pedir("GET", "/api/agendamento/sincronizar", null, null).statusCode());
        assertEquals(401, pedir("POST", "/api/sincronizacao", null, null).statusCode());

        for (int i = 0; i < 5; i++) {
            pedir("POST", "/api/login", FORMULARIO, "username=dono@exemplo.com&password=errada-errada");
        }
        assertEquals(423, pedir("POST", "/api/login", FORMULARIO,
            "username=dono@exemplo.com&password=senha-de-teste").statusCode());
    }
}
