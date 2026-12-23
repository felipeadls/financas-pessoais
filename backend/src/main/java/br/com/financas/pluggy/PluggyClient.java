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

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import br.com.financas.extrato.Conta;
import br.com.financas.extrato.Lancamento;
import br.com.financas.extrato.Texto;

/** Lê contas e lançamentos na API da Pluggy. Só faz leitura: a API usada aqui não movimenta dinheiro. */
@Component
public class PluggyClient {

    private static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");
    private static final int LIMITE_DE_PAGINAS = 200;

    record Credenciais(String clientId, String clientSecret) {
    }

    record Chave(String apiKey) {
    }

    record ContaPluggy(String id, String type, String owner, String taxNumber) {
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
                           String category, Pagamento paymentData) {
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

    public List<Lancamento> buscar(LocalDate desde) {
        String chave = http.post().uri(URI.create(url + "/auth"))
            .contentType(MediaType.APPLICATION_JSON)
            .body(new Credenciais(clientId, clientSecret))
            .retrieve().body(Chave.class).apiKey();

        List<Lancamento> lancamentos = new ArrayList<>();
        for (String item : itens) {
            for (ContaPluggy conta : ler("/accounts?itemId=" + item, chave, Contas.class).results()) {
                Conta tipo = "CREDIT".equals(conta.type()) ? Conta.CARTAO_CREDITO : Conta.CONTA_CORRENTE;
                String proxima = "?accountId=" + conta.id() + "&dateFrom=" + desde;
                for (int i = 0; proxima != null && i < LIMITE_DE_PAGINAS; i++) {
                    Pagina pagina = ler("/v2/transactions" + proxima, chave, Pagina.class);
                    pagina.results().stream()
                        .filter(t -> !"PENDING".equals(t.status())) // só entra o que o banco já confirmou
                        .map(t -> converter(t, tipo, conta))
                        .filter(l -> !l.data().isAfter(LocalDate.now(BRASILIA))) // parcelas futuras
                        .forEach(lancamentos::add);
                    proxima = pagina.next();
                }
            }
        }
        return lancamentos;
    }

    private <T> T ler(String caminho, String chave, Class<T> tipo) {
        return http.get().uri(URI.create(url + caminho)).header("X-API-KEY", chave).retrieve().body(tipo);
    }

    /** O sinal do valor muda entre conta e cartão; o campo type (DEBIT = saída) vale para os dois. */
    static Lancamento converter(TransacaoPluggy t, Conta conta, ContaPluggy dona) {
        BigDecimal valor = t.amount().abs().setScale(2, RoundingMode.HALF_UP);
        String descricao = t.description() == null || t.description().isBlank() ? "Sem descrição" : t.description().strip();
        // Sem idBanco: se a conta for reconectada, a Pluggy pode gerar identificadores novos
        return new Lancamento(conta, data(t.date()), "DEBIT".equals(t.type()) ? valor.negate() : valor, descricao, null,
            conta == Conta.CONTA_CORRENTE && entreContasDaMesmaPessoa(t, dona));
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
