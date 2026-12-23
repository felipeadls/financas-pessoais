package br.com.financas.pluggy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import br.com.financas.extrato.Conta;
import br.com.financas.extrato.Lancamento;
import br.com.financas.extrato.Texto;
import br.com.financas.fatura.Fatura;

/** Lê contas e lançamentos na API da Pluggy. Só faz leitura: a API usada aqui não movimenta dinheiro. */
@Component
public class PluggyClient {

    private static final Logger log = LoggerFactory.getLogger(PluggyClient.class);
    private static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");
    private static final int LIMITE_DE_PAGINAS = 200;

    record Credenciais(String clientId, String clientSecret) {
    }

    record Chave(String apiKey) {
    }

    record Credito(BigDecimal creditLimit, BigDecimal availableCreditLimit, String balanceDueDate) {
    }

    record ContaPluggy(String id, String type, String owner, String taxNumber, String name, Credito creditData) {
    }

    record FaturaPluggy(String id, String dueDate, BigDecimal totalAmount) {
    }

    record Faturas(List<FaturaPluggy> results) {
    }

    record Parcelamento(Integer installmentNumber, Integer totalInstallments, String purchaseDate, String billId) {
    }

    /** Tudo o que uma busca trouxe. */
    record Leitura(List<Lancamento> lancamentos, List<Cartao> cartoes, List<Fatura> faturas) {
    }

    record Contas(List<ContaPluggy> results) {
    }

    record Documento(String value) {
    }

    record Pessoa(String name, Documento documentNumber) {

        String documento() {
            return documentNumber == null ? null : documentNumber.value();
        }
    }

    record Pagamento(Pessoa payer, Pessoa receiver) {
    }

    record TransacaoPluggy(String date, String description, BigDecimal amount, String type, String status,
                           String category, Pagamento paymentData, Parcelamento creditCardMetadata) {
    }

    /** next é a query string pronta da próxima página, ou null na última. */
    record Pagina(List<TransacaoPluggy> results, String next) {
    }

    private final RestClient http;
    private final String url;
    private final String clientId;
    private final String clientSecret;
    private final List<String> itens;

    public PluggyClient(@Value("${pluggy.url}") String url,
                        @Value("${pluggy.client-id}") String clientId,
                        @Value("${pluggy.client-secret}") String clientSecret,
                        @Value("${pluggy.item-id}") List<String> itens) {
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory();
        fabrica.setReadTimeout(Duration.ofSeconds(30));
        this.http = RestClient.builder().requestFactory(fabrica).build();
        this.url = url;
        this.clientId = clientId.strip();
        this.clientSecret = clientSecret.strip();
        this.itens = itens.stream().map(String::strip).filter(i -> !i.isEmpty()).toList();
    }

    public boolean configurado() {
        return !clientId.isEmpty() && !clientSecret.isEmpty() && !itens.isEmpty();
    }

    Leitura buscar(LocalDate desde) {
        String chave = http.post().uri(URI.create(url + "/auth"))
            .contentType(MediaType.APPLICATION_JSON)
            .body(new Credenciais(clientId, clientSecret))
            .retrieve().body(Chave.class).apiKey();

        LocalDate hoje = LocalDate.now(BRASILIA);
        Leitura leitura = new Leitura(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        for (String item : itens) {
            for (ContaPluggy conta : ler("/accounts?itemId=" + item, chave, Contas.class).results()) {
                Conta tipo = "CREDIT".equals(conta.type()) ? Conta.CARTAO_CREDITO : Conta.CONTA_CORRENTE;
                if (tipo == Conta.CARTAO_CREDITO) {
                    lerCartao(conta, chave, leitura);
                }
                List<TransacaoPluggy> recebidas = new ArrayList<>();
                String proxima = "?accountId=" + conta.id() + "&dateFrom=" + desde;
                for (int i = 0; proxima != null && i < LIMITE_DE_PAGINAS; i++) {
                    Pagina pagina = ler("/v2/transactions" + proxima, chave, Pagina.class);
                    recebidas.addAll(pagina.results());
                    proxima = pagina.next();
                }
                resumirNoRegistro(tipo, recebidas, hoje);
                if (tipo == Conta.CARTAO_CREDITO) {
                    try {
                        diagnosticar(item, conta, chave, recebidas, leitura.faturas());
                    } catch (RuntimeException e) {
                        log.info("DIAG falhou {}", e.toString());
                    }
                } else {
                    recebidas.stream().filter(t -> data(t.date()).isAfter(hoje.minusDays(75)) && t.description() != null
                            && t.description().toLowerCase().contains("fatura"))
                        .forEach(t -> log.info("DIAG conta fatura {} {} {}", data(t.date()), t.type(), t.amount()));
                }
                Map<String, LocalDate> vencimentos = leitura.faturas().stream()
                    .collect(Collectors.toMap(Fatura::getId, Fatura::getVencimento, (a, x) -> a));
                recebidas.stream()
                    // Na conta, pendente é agendamento ou bloqueio. No cartão, é compra feita em fatura aberta.
                    .filter(t -> tipo == Conta.CARTAO_CREDITO || !"PENDING".equals(t.status()))
                    .map(t -> converter(t, tipo, conta, vencimentos))
                    .filter(l -> !l.data().isAfter(hoje)) // parcelas futuras
                    .forEach(leitura.lancamentos()::add);
            }
        }
        return leitura;
    }

    private void lerCartao(ContaPluggy conta, String chave, Leitura leitura) {
        Credito c = conta.creditData();
        leitura.cartoes().add(new Cartao(conta.id(), conta.name(), c == null ? null : c.creditLimit(),
            c == null ? null : c.availableCreditLimit(),
            c == null || c.balanceDueDate() == null ? null : LocalDate.parse(c.balanceDueDate().substring(0, 10))));
        try {
            ler("/bills?accountId=" + conta.id(), chave, Faturas.class).results().stream()
                .filter(f -> f.dueDate() != null && f.totalAmount() != null)
                .map(f -> new Fatura(f.id(), conta.id(), data(f.dueDate()), f.totalAmount()))
                .forEach(leitura.faturas()::add);
        } catch (RestClientResponseException e) {
            // As faturas são um complemento: sem elas, as compras ainda precisam entrar
            log.warn("Pluggy: faturas indisponíveis (HTTP {})", e.getStatusCode().value());
        }
    }

    /** TEMPORÁRIO: valores e datas para conferir a fatura, sem nomes de lojas. */
    @SuppressWarnings("unchecked")
    private void diagnosticar(String item, ContaPluggy conta, String chave, List<TransacaoPluggy> ts, List<Fatura> faturas) {
        Map<String, Object> i = ler("/items/" + item, chave, Map.class);
        log.info("DIAG item status={} execucao={} atualizado={} produtos={}", i.get("status"), i.get("executionStatus"),
            i.get("lastUpdatedAt"), i.get("statusDetail"));
        Map<String, Object> c = ler("/accounts/" + conta.id(), chave, Map.class);
        log.info("DIAG cartao balance={} credito={}", c.get("balance"), c.get("creditData"));
        List<Map<String, Object>> bs = (List<Map<String, Object>>) ler("/bills?accountId=" + conta.id(), chave, Map.class).get("results");
        bs.stream().sorted((a, x) -> String.valueOf(x.get("dueDate")).compareTo(String.valueOf(a.get("dueDate")))).limit(4)
            .forEach(f -> {
                f.keySet().removeIf(k -> k.toLowerCase().endsWith("id"));
                log.info("DIAG fatura {}", f);
            });
        LocalDate desde = LocalDate.now().minusDays(48);
        ts.stream().filter(t -> !data(t.date()).isBefore(desde)).sorted(java.util.Comparator.comparing(TransacaoPluggy::date)).forEach(t -> {
            var p = t.creditCardMetadata();
            String d = t.description() == null ? "" : t.description().toLowerCase();
            String tipo = d.contains("pagamento") ? "PAGTO" : d.contains("parcelamento") ? "FAT-PARC" : d.contains("pix") ? "PIX"
                : d.contains("juros") || d.contains("multa") || d.contains("iof") || d.contains("encargo") || d.contains("saldo")
                    || d.contains("rotativo") ? "ENCARGO:" + d : "COMPRA";
            log.info("DIAG tx {} {} {} {} {} parc={}/{} fatura={}", data(t.date()), t.date().substring(11, 16), t.status(), t.type(),
                t.amount() + " " + tipo, p == null ? null : p.installmentNumber(), p == null ? null : p.totalInstallments(),
                p == null || p.billId() == null ? null : faturas.stream().filter(f -> f.getId().equals(p.billId()))
                    .map(f -> f.getVencimento().toString()).findFirst().orElse("?"));
        });
    }

    /** Só contagens, sem valores nem descrições, para entender o que o banco envia. */
    private static void resumirNoRegistro(Conta tipo, List<TransacaoPluggy> recebidas, LocalDate hoje) {
        log.info("Pluggy {}: {} recebidos, {} pendentes, {} com data futura, {} parcelados, "
                + "{} de segunda parcela em diante com a data da compra",
            tipo, recebidas.size(),
            recebidas.stream().filter(t -> "PENDING".equals(t.status())).count(),
            recebidas.stream().filter(t -> data(t.date()).isAfter(hoje)).count(),
            recebidas.stream().filter(t -> t.creditCardMetadata() != null
                && t.creditCardMetadata().installmentNumber() != null).count(),
            recebidas.stream().filter(t -> t.creditCardMetadata() != null
                && t.creditCardMetadata().installmentNumber() != null
                && t.creditCardMetadata().installmentNumber() > 1
                && t.creditCardMetadata().purchaseDate() != null
                && t.creditCardMetadata().purchaseDate().startsWith(data(t.date()).toString())).count());
    }

    private <T> T ler(String caminho, String chave, Class<T> tipo) {
        return http.get().uri(URI.create(url + caminho)).header("X-API-KEY", chave).retrieve().body(tipo);
    }

    /** O sinal do valor muda entre conta e cartão; o campo type (DEBIT = saída) vale para os dois. */
    static Lancamento converter(TransacaoPluggy t, Conta conta, ContaPluggy dona,
                                Map<String, LocalDate> vencimentos) {
        BigDecimal valor = t.amount().abs().setScale(2, RoundingMode.HALF_UP);
        String descricao = t.description() == null || t.description().isBlank() ? "Sem descrição" : t.description().strip();
        Parcelamento p = t.creditCardMetadata();
        // Sem idBanco: se a conta for reconectada, a Pluggy pode gerar identificadores novos
        return new Lancamento(conta, data(t.date()), "DEBIT".equals(t.type()) ? valor.negate() : valor, descricao, null,
            conta == Conta.CONTA_CORRENTE && entreContasDaMesmaPessoa(t, dona), "PENDING".equals(t.status()),
            p == null ? null : p.installmentNumber(), p == null ? null : p.totalInstallments(),
            p == null || p.billId() == null ? null : vencimentos.get(p.billId()));
    }

    /** O banco nem sempre preenche tudo, então vale qualquer um dos sinais: categoria, documento ou nome. */
    static boolean entreContasDaMesmaPessoa(TransacaoPluggy t, ContaPluggy dona) {
        if (t.category() != null && t.category().startsWith("Same person transfer")) {
            return true;
        }
        Pagamento p = t.paymentData();
        Pessoa outra = p == null ? null : "DEBIT".equals(t.type()) ? p.receiver() : p.payer();
        Pessoa titular = p == null ? null : "DEBIT".equals(t.type()) ? p.payer() : p.receiver();
        if (outra != null && outra.documento() != null) {
            String documento = digitos(outra.documento());
            if (!documento.isEmpty() && (documento.equals(digitos(dona.taxNumber()))
                || titular != null && documento.equals(digitos(titular.documento())))) {
                return true;
            }
        }
        // Só o nome completo: um sobrenome igual pode ser de um parente
        String nome = dona.owner() == null ? "" : Texto.normalizar(dona.owner());
        if (nome.split(" ").length < 3) {
            return false;
        }
        return outra != null && outra.name() != null && Texto.normalizar(outra.name()).equals(nome)
            || t.description() != null && (" " + Texto.normalizar(t.description()) + " ").contains(" " + nome + " ");
    }

    private static String digitos(String documento) {
        return documento == null ? "" : documento.replaceAll("[^0-9]", "");
    }

    /** Meia-noite em UTC é uma data sem hora; converter para Brasília cairia no dia anterior. */
    private static LocalDate data(String texto) {
        OffsetDateTime momento = OffsetDateTime.parse(texto).withOffsetSameInstant(ZoneOffset.UTC);
        return momento.toLocalTime().equals(LocalTime.MIDNIGHT)
            ? momento.toLocalDate()
            : momento.atZoneSameInstant(BRASILIA).toLocalDate();
    }
}
