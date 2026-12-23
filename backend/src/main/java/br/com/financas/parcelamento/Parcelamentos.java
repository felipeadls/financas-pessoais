package br.com.financas.parcelamento;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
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
    private static final BigDecimal DIFERENCA_DE_VALOR = BigDecimal.ONE;
    private static final int FOLGA_EM_MESES = 2;

    private static final Pattern NO_FIM_DO_NOME =
        Pattern.compile("(?i)[\\s\\-|]*(?:parcela|parc\\.?)?\\s*\\b(\\d{1,2})\\s*(?:/|de)\\s*(\\d{1,2})\\s*$");

    /** @param valor positivo; parcela e total podem ser null quando só aparecem na descrição */
    public record Cobranca(LocalDate data, BigDecimal valor, String descricao, Integer parcela, Integer total,
                           Categoria categoria) {
    }

    public record Compra(String nome, Categoria categoria, int parcela, int total, BigDecimal valor, int faltam,
                         BigDecimal restante, String terminaEm) {
    }

    public record MesPrevisto(String mes, BigDecimal total) {
    }

    public record Resumo(BigDecimal restante, List<Compra> compras, List<MesPrevisto> proximosMeses) {
    }

    private Parcelamentos() {
    }

    public static Resumo resumir(List<Cobranca> cobrancas, LocalDate hoje) {
        List<Compra> compras = new ArrayList<>();
        Map<YearMonth, BigDecimal> porMes = new TreeMap<>();
        BigDecimal restante = BigDecimal.ZERO;

        for (Cobranca ultima : ultimasDeCadaCompra(cobrancas)) {
            int faltam = ultima.total() - ultima.parcela();
            if (faltam <= 0 || ultima.data().isBefore(hoje.minusDays(DIAS_SEM_COBRANCA))) {
                continue;
            }
            YearMonth mes = YearMonth.from(ultima.data());
            for (int i = 1; i <= faltam; i++) {
                porMes.merge(mes.plusMonths(i), ultima.valor(), BigDecimal::add);
            }
            BigDecimal falta = ultima.valor().multiply(BigDecimal.valueOf(faltam));
            restante = restante.add(falta);
            compras.add(new Compra(nome(ultima.descricao()), ultima.categoria(), ultima.parcela(), ultima.total(),
                ultima.valor(), faltam, falta, mes.plusMonths(faltam).toString()));
        }
        compras.sort(Comparator.comparing(Compra::restante).reversed().thenComparing(Compra::nome));
        return new Resumo(restante, compras, porMes.entrySet().stream()
            .map(e -> new MesPrevisto(e.getKey().toString(), e.getValue())).toList());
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
