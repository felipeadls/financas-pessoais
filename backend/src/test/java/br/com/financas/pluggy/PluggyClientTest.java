package br.com.financas.pluggy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import br.com.financas.extrato.Conta;
import br.com.financas.extrato.Lancamento;

/** Usa um servidor local que responde no formato documentado pela Pluggy. */
class PluggyClientTest {

    private static String responder(String metodo, String caminho, String chave, String corpo) {
        if (metodo.equals("POST") && caminho.equals("/auth") && corpo.contains("\"clientSecret\":\"segredo\"")) {
            return "{\"apiKey\":\"k\"}";
        }
        if (!"k".equals(chave)) {
            return null;
        }
        return switch (caminho) {
            case "/accounts?itemId=item-1" -> """
                {"total":2,"results":[{"id":"c1","type":"BANK","name":"Conta"},{"id":"c2","type":"CREDIT",
                "name":"Cartao","balance":600,"creditData":{"creditLimit":1000,"availableCreditLimit":400,"balanceDueDate":null}}]}""";
            case "/v2/transactions?accountId=c1&dateFrom=2026-01-01" -> """
                {"results":[{"id":"1","date":"2026-01-05T00:00:00.000Z","description":"Pix recebido",
                "amount":100,"type":"CREDIT","status":"POSTED"}],"next":"?accountId=c1&after=MjAy=="}""";
            case "/v2/transactions?accountId=c1&after=MjAy==" -> """
                {"results":[{"id":"2","date":"2026-01-07T01:30:00.000Z","description":"Boleto",
                "amount":-30.5,"type":"DEBIT","status":"POSTED"}],"next":null}""";
            case "/v2/transactions?accountId=c2&dateFrom=2026-01-01" -> """
                {"results":[
                {"id":"3","date":"2026-01-08T03:00:00.000Z","description":"Loja","amount":20,"type":"DEBIT","status":"POSTED"},
                {"id":"4","date":"2026-01-09T03:00:00.000Z","description":"Loja","amount":9,"type":"DEBIT","status":"PENDING",
                 "creditCardMetadata":{"installmentNumber":2,"totalInstallments":3}},
                {"id":"5","date":"2099-01-09T03:00:00.000Z","description":"Parcela","amount":9,"type":"DEBIT","status":"POSTED"},
                {"id":"6","date":"2026-01-10T03:00:00.000Z","description":"Pagamento recebido","amount":-20,"type":"CREDIT","status":"POSTED"}
                ],"next":null}""";
            case "/bills?accountId=c2" -> """
                {"results":[{"id":"f1","dueDate":"2026-01-15T00:00:00.000Z","billClosingDate":"2026-01-07T00:00:00.000Z","totalAmount":321.4955,"payments":[{"amount":200},{"amount":121.5}]}]}""";
            case "/items/item-1" -> "{\"lastUpdatedAt\":\"2026-01-10T12:00:00.000Z\"}";
            default -> null;
        };
    }

    private static boolean proprio(String descricao, String categoria, PluggyClient.Pagamento pagamento) {
        var dona = new PluggyClient.ContaPluggy("c", "BANK", "José Exemplo da Silva", "111.222.333-44", "Conta", null, null);
        return PluggyClient.entreContasDaMesmaPessoa(new PluggyClient.TransacaoPluggy("2026-01-05T00:00:00Z",
            descricao, BigDecimal.TEN, "DEBIT", "POSTED", categoria, pagamento, null), dona);
    }

    private static PluggyClient.Pagamento para(String nome, String documento) {
        return new PluggyClient.Pagamento(null, new PluggyClient.Pessoa(nome,
            documento == null ? null : new PluggyClient.Documento(documento)));
    }

    @Test
    void reconheceTransferenciaEntreContasDaMesmaPessoa() {
        assertTrue(proprio("Pix", "Same person transfer - PIX", null));
        assertTrue(proprio("Pix", null, para(null, "11122233344")));
        assertTrue(proprio("Pix", null, para("JOSE EXEMPLO DA SILVA", null)));
        assertTrue(proprio("Transferência enviada|Jose Exemplo da Silva", null, null));

        assertFalse(proprio("Transferência enviada|Maria da Silva", null, para("Maria da Silva", "99988877766")));
        assertFalse(proprio("Pix", null, null));
    }

    @Test
    void buscaTodasAsPaginasEAcertaSinalEData() throws Exception {
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", troca -> {
            String corpo = new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String resposta = responder(troca.getRequestMethod(), troca.getRequestURI().toString(),
                troca.getRequestHeaders().getFirst("X-API-KEY"), corpo);
            byte[] bytes = (resposta == null ? "{}" : resposta).getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().set("Content-Type", "application/json");
            troca.sendResponseHeaders(resposta == null ? 404 : 200, bytes.length);
            troca.getResponseBody().write(bytes);
            troca.close();
        });
        servidor.start();
        try {
            var cliente = new PluggyClient("http://127.0.0.1:" + servidor.getAddress().getPort(),
                "id", "segredo", List.of("item-1"));
            var leitura = cliente.buscar(LocalDate.of(2026, 1, 1));
            assertEquals(List.of(
                new Lancamento(Conta.CONTA_CORRENTE, LocalDate.of(2026, 1, 5), new BigDecimal("100.00"), "Pix recebido", null),
                new Lancamento(Conta.CONTA_CORRENTE, LocalDate.of(2026, 1, 6), new BigDecimal("-30.50"), "Boleto", null),
                new Lancamento(Conta.CARTAO_CREDITO, LocalDate.of(2026, 1, 8), new BigDecimal("-20.00"), "Loja", null),
                new Lancamento(Conta.CARTAO_CREDITO, LocalDate.of(2026, 1, 9), new BigDecimal("-9.00"), "Loja", null,
                    false, true, 2, 3),
                new Lancamento(Conta.CARTAO_CREDITO, LocalDate.of(2026, 1, 10), new BigDecimal("20.00"), "Pagamento recebido", null)),
                leitura.lancamentos());
            assertEquals(new BigDecimal("1000"), leitura.cartoes().getFirst().getLimite());
            assertEquals(new BigDecimal("600"), leitura.cartoes().getFirst().getUsado());
            assertEquals(new BigDecimal("9"), leitura.cartoes().getFirst().getParcelasFuturas());
            assertEquals(new BigDecimal("321.50"), leitura.faturas().getFirst().getTotal());
            assertEquals(LocalDate.of(2026, 1, 7), leitura.faturas().getFirst().getFechamento());
            assertEquals(new BigDecimal("321.5"), leitura.faturas().getFirst().getPago());
            assertEquals(LocalDate.of(2026, 1, 15), leitura.faturas().getFirst().getVencimento());
        } finally {
            servidor.stop(0);
        }
    }
}
