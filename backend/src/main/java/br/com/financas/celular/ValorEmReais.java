package br.com.financas.celular;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Lê o valor como o iPhone ou a pessoa escreve: "R$ 1.234,56", "1234.56", "12,5" ou "12". */
final class ValorEmReais {

    private static final BigDecimal MAXIMO = new BigDecimal("1000000");

    private ValorEmReais() {
    }

    static BigDecimal ler(String texto) {
        String semMoeda = texto == null ? "" : texto.replaceAll("(?i)R\\$|BRL|[\\s\\u00a0\\u202f]", "");
        if (semMoeda.isEmpty()) {
            throw new IllegalArgumentException("Informe o valor.");
        }
        if (!semMoeda.matches("-?[0-9][0-9.,]*")) {
            throw new IllegalArgumentException("Só dá para lançar valores em reais.");
        }
        String numero = semMoeda.replace("-", "");
        int separador = Math.max(numero.lastIndexOf(','), numero.lastIndexOf('.'));
        int casas = separador < 0 ? 0 : numero.length() - separador - 1;
        // Três algarismos depois do último separador são milhar: 1.234
        boolean temCentavos = casas == 1 || casas == 2;
        String inteiros = (temCentavos ? numero.substring(0, separador) : numero).replaceAll("[.,]", "");
        BigDecimal valor = new BigDecimal(temCentavos ? inteiros + "." + numero.substring(separador + 1) : inteiros)
            .setScale(2, RoundingMode.HALF_UP);
        if (valor.signum() == 0 || valor.compareTo(MAXIMO) > 0) {
            throw new IllegalArgumentException("Confira o valor.");
        }
        return valor;
    }
}
