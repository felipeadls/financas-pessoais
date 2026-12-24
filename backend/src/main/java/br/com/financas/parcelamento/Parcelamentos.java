package br.com.financas.parcelamento;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import br.com.financas.categoria.Categoria;
import br.com.financas.extrato.Texto;

/**
 * Descobre as compras parceladas que ainda têm cobranças pela frente. O banco manda cada parcela como um
 * lançamento solto, então elas são juntadas por loja, quantidade de parcelas, valor e sequência no tempo.
 */
public final class Parcelamentos {

    /** Sem cobrança nova neste prazo, a compra foi quitada antes ou cancelada. */
    private static final int DIAS_SEM_COBRANCA = 62;
    /** Os centavos do arredondamento costumam ficar em uma das parcelas. */
    static final BigDecimal DIFERENCA_DE_VALOR = BigDecimal.ONE;
    private static final int FOLGA_EM_MESES = 2;

    private static final Pattern NO_FIM_DO_NOME =
        Pattern.compile("(?i)[\\s\\-|]*(?:parcela|parc\\.?)?\\s*\\b(\\d{1,2})\\s*(?:/|de)\\s*(\\d{1,2})\\s*$");

    /** @param valor positivo; parcela e total podem ser null quando só aparecem na descrição */
    public record Cobranca(LocalDate data, BigDecimal valor, String descricao, Integer parcela, Integer total,
                           Categoria categoria) {
    }

    public record Compra(String nome, Categoria categoria, int parcela, int total, BigDecimal valor, int faltam,
                         BigDecimal restante, String terminaEm, LocalDate ultima) {
    }

    private Parcelamentos() {
    }

    public static List<Compra> emAndamento(List<Cobranca> cobrancas, LocalDate hoje) {
        List<Compra> compras = new ArrayList<>();

        for (Cobranca ultima : ultimasDeCadaCompra(cobrancas)) {
            int faltam = ultima.total() - ultima.parcela();
            if (faltam <= 0 || ultima.data().isBefore(hoje.minusDays(DIAS_SEM_COBRANCA))) {
                continue;
            }
            compras.add(new Compra(nome(ultima.descricao()), ultima.categoria(), ultima.parcela(), ultima.total(),
                ultima.valor(), faltam, ultima.valor().multiply(BigDecimal.valueOf(faltam)),
                YearMonth.from(ultima.data()).plusMonths(faltam).toString(), ultima.data()));
        }
        compras.sort(Comparator.comparing(Compra::restante).reversed().thenComparing(Compra::nome));
        return compras;
    }

    /** Se o lançamento é uma parcela, pelo banco ou pela descrição. */
    public static boolean ehParcela(Integer total, String descricao) {
        return total != null ? total > 1 : NO_FIM_DO_NOME.matcher(descricao).find();
    }

    /** Em quantas vezes foi a compra, pelo banco ou pela descrição; null se não for parcelada. */
    public static Integer totalDeParcelas(Integer total, String descricao) {
        if (total != null) {
            return total;
        }
        Matcher m = NO_FIM_DO_NOME.matcher(descricao);
        return m.find() ? Integer.valueOf(m.group(2)) : null;
    }

    private static List<Cobranca> ultimasDeCadaCompra(List<Cobranca> cobrancas) {
        List<Cobranca> ultimas = new ArrayList<>();
        cobrancas.stream()
            .map(Parcelamentos::completar)
            .filter(c -> c.parcela() != null && c.total() != null && c.total() > 1
                && c.parcela() >= 1 && c.parcela() <= c.total())
            .sorted(Comparator.comparing(Cobranca::data).thenComparing(Cobranca::parcela))
            .forEach(c -> {
                int anterior = -1;
                for (int i = 0; i < ultimas.size(); i++) {
                    if (continua(ultimas.get(i), c)
                        && (anterior < 0 || ultimas.get(i).parcela() > ultimas.get(anterior).parcela())) {
                        anterior = i;
                    }
                }
                if (anterior < 0) {
                    ultimas.add(c);
                } else {
                    ultimas.set(anterior, c);
                }
            });
        return ultimas;
    }

    private static boolean continua(Cobranca anterior, Cobranca nova) {
        long meses = ChronoUnit.MONTHS.between(YearMonth.from(anterior.data()), YearMonth.from(nova.data()));
        return nova.parcela() > anterior.parcela()
            && nova.total().equals(anterior.total())
            && nova.valor().subtract(anterior.valor()).abs().compareTo(DIFERENCA_DE_VALOR) <= 0
            && Math.abs(nova.parcela() - anterior.parcela() - meses) <= FOLGA_EM_MESES
            && Texto.normalizar(nome(nova.descricao())).equals(Texto.normalizar(nome(anterior.descricao())));
    }

    private static Cobranca completar(Cobranca c) {
        Matcher m = NO_FIM_DO_NOME.matcher(c.descricao());
        if (c.parcela() != null || !m.find()) {
            return c;
        }
        return new Cobranca(c.data(), c.valor(), c.descricao(), Integer.valueOf(m.group(1)),
            Integer.valueOf(m.group(2)), c.categoria());
    }

    /** "Kabum - Parcela 5/12" vira "Kabum". */
    static String nome(String descricao) {
        String nome = NO_FIM_DO_NOME.matcher(descricao).replaceFirst("").strip();
        return nome.isEmpty() ? descricao : nome;
    }
}
