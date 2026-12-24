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
import br.com.financas.fatura.Cartao;
import br.com.financas.fatura.CartaoRepository;
import br.com.financas.fatura.Fatura;
import br.com.financas.fatura.FaturaRepository;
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

    @Autowired
    private FaturaRepository faturas;

    @Autowired
    private CartaoRepository cartoes;

    private final HttpClient navegador = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();

    private HttpResponse<String> pedir(String metodo, String caminho, String tipo, String corpo) throws Exception {
        var pedido = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + porta + caminho))
            .method(metodo, corpo == null ? BodyPublishers.noBody() : BodyPublishers.ofString(corpo));
        if (tipo != null) {
            pedido.header("Content-Type", tipo);
        }
        return navegador.send(pedido.build(), BodyHandlers.ofString());
    }

    private static Lancamento cobranca(String data, String valor, String descricao, Integer parcela, Integer total,
                                       String fatura) {
        return new Lancamento(Conta.CARTAO_CREDITO, LocalDate.parse(data), new BigDecimal(valor), descricao, null, false,
            fatura == null, parcela, total, fatura == null ? null : LocalDate.parse(fatura));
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
        assertTrue(resumo.contains("{\"categoria\":\"CORRIDAS\",\"total\":20.00,"), resumo);
        assertTrue(resumo.contains("{\"categoria\":\"APPS_DE_COMIDA\",\"total\":62.30,"), resumo);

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
        assertEquals("{\"configurada\":false,\"sucessoEm\":null,\"vencida\":true,\"bancoEm\":null}",
            pedir("GET", "/api/sincronizacao", null, null).body());

        // Um Pix já gravado como gasto sai do total quando o banco informa que foi para a mesma pessoa
        var pix = new Lancamento(Conta.CONTA_CORRENTE, LocalDate.parse("2026-12-07"), new BigDecimal("-5000.00"),
            "Pix enviado", null);
        importacao.importar(List.of(pix), Origem.PLUGGY);
        assertTrue(pedir("GET", "/api/resumo", null, null).body().contains("\"pixEnviado\":5000.00"));
        importacao.importar(List.of(new Lancamento(pix.conta(), pix.data(), pix.valor(), pix.descricao(), null, true)),
            Origem.PLUGGY);
        assertTrue(pedir("GET", "/api/resumo", null, null).body().contains("\"pixEnviado\":0"));

        // Compra em fatura aberta entra; confirmada com outra data, substitui a pendente e herda a categoria
        var pendente = new Lancamento(Conta.CARTAO_CREDITO, LocalDate.parse("2026-12-10"), new BigDecimal("-33.00"),
            "Loja X", null, false, true, null, null);
        importacao.importar(List.of(pendente), Origem.PLUGGY);
        String comPendente = pedir("GET", "/api/transacoes?mes=2026-12", null, null).body();
        assertTrue(comPendente.contains("\"pendente\":true"), comPendente);
        String idPendente = comPendente.replaceFirst("(?s).*?\"id\":(\\d+).*", "$1"); // o mais recente
        pedir("PATCH", "/api/transacoes/" + idPendente + "/categoria", JSON, "{\"categoria\":\"SAUDE\"}");
        assertEquals(204, pedir("PATCH", "/api/transacoes/" + idPendente + "/identificacao", JSON,
            "{\"anotacao\":\" Remédio \",\"pessoa\":\"\",\"fonte\":\"Reserva\"}").statusCode());
        assertEquals("{\"pessoas\":[],\"fontes\":[\"Reserva\"]}", pedir("GET", "/api/sugestoes", null, null).body());
        importacao.importar(List.of(compra("2026-12-01", "-1.00", "Outra"), compra("2026-12-11", "-33.00", "LOJA X SP")),
            Origem.PLUGGY);
        String confirmada = pedir("GET", "/api/transacoes?mes=2026-12", null, null).body();
        assertFalse(confirmada.contains("\"pendente\":true"), confirmada);
        assertTrue(confirmada.contains("\"anotacao\":\"Remédio\",\"pessoa\":null,\"fonte\":\"Reserva\""), confirmada);
        assertTrue(pedir("GET", "/api/resumo", null, null).body().contains("{\"categoria\":\"SAUDE\",\"total\":33.00}"));
        // Composição das faturas
        faturas.save(new Fatura("f", "c", LocalDate.parse("2026-12-21"), new BigDecimal("500.00")));
        importacao.importar(List.of(
            cobranca("2026-11-13", "-370.00", "Notebook 9/10", 9, 10, "2026-12-21"),
            cobranca("2026-12-08", "-100.00", "Pix no crédito Fulano", null, null, "2026-12-21"),
            cobranca("2026-12-18", "350.00", "Pagamento recebido", null, null, null),
            cobranca("2026-11-20", "-42.00", "Compra antiga que o banco ainda não cobrou", null, null, null),
            cobranca("2026-12-13", "-370.00", "Notebook 10/10", 10, 10, null)), Origem.PLUGGY);
        String painel = pedir("GET", "/api/faturas", null, null).body();
        assertTrue(painel.contains("\"mes\":\"2026-12\",\"vencimento\":\"2026-12-21\",\"aberta\":false,\"total\":500.00,"
            + "\"parcelas\":370.00,\"compras\":0,\"pix\":100.00,\"ajustes\":30.00,\"pago\":350.00,\"falta\":150.00"), painel);
        assertTrue(painel.contains("\"mes\":\"2027-01\""), painel);
        String aberta = pedir("GET", "/api/faturas/2027-01", null, null).body();
        assertTrue(aberta.contains("\"grupo\":\"PARCELA\"") && aberta.contains("Notebook 10/10"), aberta);

        assertTrue(aberta.contains("Compra antiga"), aberta);
        assertEquals("[]", pedir("GET", "/api/cartoes", null, null).body());

        // Limite tomado = fatura aberta + parcelas futuras + o que falta da fechada + o que o banco não detalhou
        BigDecimal totalAberto = new BigDecimal(painel.replaceFirst("(?s).*?\"aberta\":true,\"total\":([\\d.]+).*", "$1"));
        cartoes.save(new Cartao("c", "Cartão", new BigDecimal("9000"), new BigDecimal("5000"), null,
            totalAberto.add(new BigDecimal("1245.26")), new BigDecimal("1000.00"), null));
        String conferido = pedir("GET", "/api/faturas", null, null).body();
        assertTrue(conferido.contains("\"semDetalhe\":95.26"), conferido);
        assertTrue(conferido.contains("\"aberta\":true,\"total\":" + totalAberto.add(new BigDecimal("95.26"))), conferido);

        // Com faturas, o período do app é a fatura: a compra de 08/12 é de dezembro e a parcela de 13/12, de janeiro
        // O nome dado a uma parcela vale para a compra toda, com a folga de centavos, e só para ela
        String nomear = "{\"descricao\":\"Notebook 10/10\",\"totalParcelas\":10,\"valor\":370.40,\"nome\":\"%s\"}";
        assertEquals(204, pedir("PATCH", "/api/parcelas/nome", JSON, nomear.formatted(" Meu notebook ")).statusCode());
        assertTrue(pedir("GET", "/api/faturas/2027-01", null, null).body().contains("\"apelido\":\"Meu notebook\""));
        assertTrue(pedir("GET", "/api/faturas/2026-12", null, null).body().contains("\"apelido\":\"Meu notebook\""));
        assertEquals(204, pedir("PATCH", "/api/parcelas/nome", JSON, nomear.formatted("")).statusCode());
        assertFalse(pedir("GET", "/api/faturas/2027-01", null, null).body().contains("Meu notebook"));

        String ciclo = pedir("GET", "/api/resumo", null, null).body();
        assertTrue(ciclo.contains("\"mes\":\"2027-01\",\"primeiroMes\":\"2026-12\",\"ultimoMes\":\"2027-01\","
            + "\"inicio\":\"2026-12-13\",\"fim\":\"2027-01-12\",\"vencimento\":\"2027-01-21\",\"aberta\":true,"
            + "\"totalDaFatura\":" + totalAberto.add(new BigDecimal("95.26"))), ciclo);
        String deJaneiro = pedir("GET", "/api/transacoes?mes=2027-01", null, null).body();
        assertTrue(deJaneiro.contains("Notebook 10/10") && !deJaneiro.contains("Notebook 9/10"), deJaneiro);
        assertTrue(pedir("GET", "/api/transacoes?mes=2026-12", null, null).body().contains("Notebook 9/10"));

        // Apple Pay: entra na hora, soma na fatura e dá lugar à versão do banco sem contar em dobro
        String compraNoIphone = "{\"chave\":\"%s\",\"valor\":\"R$ 1.012,34\",\"loja\":\"Padaria Nova\"}";
        assertEquals(401, pedir("POST", "/api/celular/compras", JSON, compraNoIphone.formatted("x")).statusCode());
        String chave = pedir("POST", "/api/celular/chave", null, null).body().replaceFirst("\\{\"chave\":\"([^\"]+)\"}", "$1");
        assertEquals(401, pedir("POST", "/api/celular/compras", JSON, compraNoIphone.formatted("errada")).statusCode());
        var semLogin = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
            URI.create("http://127.0.0.1:" + porta + "/api/celular/compras")).header("Content-Type", JSON)
            .POST(BodyPublishers.ofString(compraNoIphone.formatted(chave))).build(), BodyHandlers.ofString());
        assertEquals("{\"mensagem\":\"Lançado: R$ 1012,34 em Padaria Nova\"}", semLogin.body());
        pedir("POST", "/api/celular/compras", JSON, compraNoIphone.formatted(chave)); // disparo repetido
        String comProvisorio = pedir("GET", "/api/faturas", null, null).body();
        assertTrue(comProvisorio.contains("\"aberta\":true,\"total\":" + totalAberto.add(new BigDecimal("1107.60"))), comProvisorio);
        assertTrue(pedir("GET", "/api/faturas/2027-01", null, null).body().contains("\"provisorio\":true"));
        assertTrue(comProvisorio.contains("\"variaveis\":1012.34"), comProvisorio);
        assertTrue(comProvisorio.contains("{\"grupo\":\"VARIAVEL\",\"categoria\":null,\"total\":1012.34}"), comProvisorio);
        assertTrue(comProvisorio.contains("{\"grupo\":\"PARCELA\",\"categoria\":null,\"total\":370.00}"), comProvisorio);

        importacao.importar(List.of(cobranca(LocalDate.now().toString(), "-1012.34", "PADARIA NOVA SP", null, null, null)),
            Origem.PLUGGY);
        String confirmado = pedir("GET", "/api/faturas/2027-01", null, null).body();
        assertTrue(confirmado.contains("PADARIA NOVA SP") && !confirmado.contains("\"provisorio\":true"), confirmado);
        assertTrue(confirmado.contains("\"grupo\":\"VARIAVEL\""), confirmado); // continua no grupo depois de confirmada
        String idDaPadaria = confirmado.replaceFirst("(?s).*\"id\":(\\d+),[^{}]*PADARIA NOVA SP.*", "$1");
        assertEquals(204, pedir("PATCH", "/api/transacoes/" + idDaPadaria + "/variavel", JSON, "{\"variavel\":false}").statusCode());
        assertFalse(pedir("GET", "/api/faturas/2027-01", null, null).body().contains("\"grupo\":\"VARIAVEL\""));

        assertEquals(400, pedir("POST", "/api/celular/lancamentos", JSON,
            "{\"valor\":\"US$ 3\",\"nome\":\"Café\",\"meio\":\"CARTAO\"}").statusCode());
        assertEquals(204, pedir("POST", "/api/celular/lancamentos", JSON,
            "{\"valor\":\"7,50\",\"nome\":\"Café\",\"meio\":\"CARTAO\"}").statusCode());
        String comCafe = pedir("GET", "/api/faturas/2027-01", null, null).body();
        String idDoCafe = comCafe.replaceFirst("(?s).*\"id\":(\\d+),[^{}]*Café.*", "$1");
        assertEquals(204, pedir("DELETE", "/api/celular/lancamentos/" + idDoCafe, null, null).statusCode());
        assertEquals(404, pedir("DELETE", "/api/celular/lancamentos/" + id, null, null).statusCode());
        assertFalse(pedir("GET", "/api/faturas/2027-01", null, null).body().contains("Café"));

        assertEquals(204, pedir("DELETE", "/api/celular/chave", null, null).statusCode());
        assertEquals(401, pedir("POST", "/api/celular/compras", JSON, compraNoIphone.formatted(chave)).statusCode());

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
