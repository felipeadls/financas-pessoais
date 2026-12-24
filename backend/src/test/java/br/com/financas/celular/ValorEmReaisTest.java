package br.com.financas.celular;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class ValorEmReaisTest {

    private static void le(String esperado, String texto) {
        assertEquals(new BigDecimal(esperado), ValorEmReais.ler(texto));
    }

    @Test
    void leOsFormatosQueOIphoneManda() {
        le("1234.56", "R$\u00a01.234,56");
        le("1234.56", "R$1,234.56");
        le("12.50", "12,5");
        le("12.34", "12.34");
        le("12.00", "12");
        le("1234.00", "1.234");
        le("8.90", "BRL 8,90");
    }

    @Test
    void recusaOutraMoedaEValorVazio() {
        for (String texto : new String[] {"US$ 10,00", "€ 5", "", "0,00", "abc", null}) {
            assertThrows(IllegalArgumentException.class, () -> ValorEmReais.ler(texto));
        }
    }
}
