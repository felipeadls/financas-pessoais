package br.com.financas.extrato;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * OFX parece XML, mas muitos bancos deixam as tags de campo sem fechamento.
 * Por isso a leitura é por expressão regular, e não por um parser de XML.
 */
final class LeitorOfx {

    private static final Pattern LANCAMENTO = Pattern.compile(
        "<STMTTRN>(.*?)(?=</STMTTRN>|<STMTTRN>|</BANKTRANLIST>|\\z)",
        Pattern.DOTALL | Pattern.CASE_INSENSITIVE);

    private LeitorOfx() {
    }

    static List<Lancamento> ler(String texto) {
        String maiusculo = texto.toUpperCase();
        Conta conta = maiusculo.contains("<CREDITCARDMSGSRSV1>") || maiusculo.contains("<CCSTMTRS>")
            ? Conta.CARTAO_CREDITO
            : Conta.CONTA_CORRENTE;

        List<Lancamento> lancamentos = new ArrayList<>();
        Matcher blocos = LANCAMENTO.matcher(texto);
        while (blocos.find()) {
            String bloco = blocos.group(1);
            String data = campo(bloco, "DTPOSTED");
            String valor = campo(bloco, "TRNAMT");
            String descricao = campo(bloco, "MEMO");
            if (descricao == null) {
                descricao = campo(bloco, "NAME");
            }
            try {
                lancamentos.add(new Lancamento(
                    conta,
                    LocalDate.parse(data.substring(0, 8), DateTimeFormatter.BASIC_ISO_DATE),
                    Texto.valor(valor),
                    descricao == null ? "Sem descrição" : descricao,
                    idValido(campo(bloco, "FITID"))));
            } catch (RuntimeException e) {
                throw new ArquivoInvalidoException("O lançamento " + (lancamentos.size() + 1)
                    + " do OFX está sem data ou valor válido. Exporte o arquivo de novo pelo app do banco.");
            }
        }
        return lancamentos;
    }

    private static String campo(String bloco, String tag) {
        Matcher m = Pattern.compile("<" + tag + ">([^<\\r\\n]*)", Pattern.CASE_INSENSITIVE).matcher(bloco);
        if (!m.find() || m.group(1).isBlank()) {
            return null;
        }
        return m.group(1).strip()
            .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&amp;", "&");
    }

    /** Alguns bancos preenchem o identificador só com zeros, o que não identifica nada. */
    private static String idValido(String id) {
        return id == null || id.matches("0*") ? null : id;
    }
}
