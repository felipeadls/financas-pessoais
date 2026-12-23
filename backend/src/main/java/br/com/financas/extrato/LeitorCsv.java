package br.com.financas.extrato;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Lê os dois CSVs do Nubank:
 * <ul>
 *   <li>conta: Data, Valor, Identificador, Descrição (saída é negativa)</li>
 *   <li>fatura: date, title, amount (compra é positiva, então o sinal é invertido)</li>
 * </ul>
 */
final class LeitorCsv {

    private LeitorCsv() {
    }

    static List<Lancamento> ler(String texto) {
        List<List<String>> linhas = separar(texto);
        if (linhas.isEmpty()) {
            throw new ArquivoInvalidoException("O arquivo está vazio.");
        }
        List<String> cabecalho = linhas.getFirst().stream().map(Texto::normalizar).toList();

        if (cabecalho.containsAll(List.of("date", "title", "amount"))) {
            return converter(linhas, Conta.CARTAO_CREDITO,
                cabecalho.indexOf("date"), cabecalho.indexOf("amount"), cabecalho.indexOf("title"), -1);
        }
        if (cabecalho.containsAll(List.of("data", "valor", "descricao"))) {
            return converter(linhas, Conta.CONTA_CORRENTE,
                cabecalho.indexOf("data"), cabecalho.indexOf("valor"), cabecalho.indexOf("descricao"),
                cabecalho.indexOf("identificador"));
        }
        throw new ArquivoInvalidoException(
            "Não reconheci as colunas deste CSV. Use o extrato da conta ou a fatura exportados pelo app do Nubank.");
    }

    private static List<Lancamento> converter(List<List<String>> linhas, Conta conta,
                                              int data, int valor, int descricao, int id) {
        List<Lancamento> lancamentos = new ArrayList<>();
        for (int i = 1; i < linhas.size(); i++) {
            List<String> linha = linhas.get(i);
            try {
                BigDecimal quantia = Texto.valor(linha.get(valor));
                String idBanco = id < 0 || linha.get(id).isBlank() ? null : linha.get(id).strip();
                lancamentos.add(new Lancamento(
                    conta,
                    data(linha.get(data).strip()),
                    conta == Conta.CARTAO_CREDITO ? quantia.negate() : quantia,
                    linha.get(descricao).strip(),
                    idBanco));
            } catch (RuntimeException e) {
                throw new ArquivoInvalidoException("Não consegui ler o lançamento " + i
                    + " do CSV. Se você editou o arquivo, exporte de novo pelo app do banco.");
            }
        }
        return lancamentos;
    }

    private static LocalDate data(String texto) {
        return texto.contains("/")
            ? LocalDate.parse(texto, DateTimeFormatter.ofPattern("dd/MM/yyyy"))
            : LocalDate.parse(texto);
    }

    /** Separa em linhas e colunas, respeitando aspas (a descrição pode conter o separador). */
    private static List<List<String>> separar(String texto) {
        String primeira = texto.lines().findFirst().orElse("");
        char separador = primeira.contains(";") ? ';' : ',';

        List<List<String>> linhas = new ArrayList<>();
        List<String> linha = new ArrayList<>();
        StringBuilder celula = new StringBuilder();
        boolean entreAspas = false;

        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if (entreAspas) {
                if (c != '"') {
                    celula.append(c);
                } else if (i + 1 < texto.length() && texto.charAt(i + 1) == '"') {
                    celula.append('"');
                    i++;
                } else {
                    entreAspas = false;
                }
            } else if (c == '"') {
                entreAspas = true;
            } else if (c == separador) {
                linha.add(celula.toString());
                celula.setLength(0);
            } else if (c == '\n') {
                fecharLinha(linhas, linha, celula);
                linha = new ArrayList<>();
            } else if (c != '\r') {
                celula.append(c);
            }
        }
        fecharLinha(linhas, linha, celula);
        return linhas;
    }

    private static void fecharLinha(List<List<String>> linhas, List<String> linha, StringBuilder celula) {
        linha.add(celula.toString());
        celula.setLength(0);
        if (linha.stream().anyMatch(valor -> !valor.isBlank())) {
            linhas.add(linha);
        }
    }
}
