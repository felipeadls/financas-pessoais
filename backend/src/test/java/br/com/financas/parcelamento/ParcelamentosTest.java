package br.com.financas.parcelamento;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import br.com.financas.categoria.Categoria;
import br.com.financas.parcelamento.Parcelamentos.Cobranca;
import br.com.financas.parcelamento.Parcelamentos.Compra;
import br.com.financas.parcelamento.Parcelamentos.MesPrevisto;

class ParcelamentosTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 23);

    private static Cobranca c(String data, String valor, String descricao, Integer parcela, Integer total) {
        return new Cobranca(LocalDate.parse(data), new BigDecimal(valor), descricao, parcela, total, Categoria.COMPRAS);
    }

    @Test
    void mostraUmaLinhaPorCompraComOQueFalta() {
        var resumo = Parcelamentos.resumir(List.of(
            c("2026-12-10", "100.00", "Kabum", 5, 7),
            c("2026-11-10", "100.00", "Kabum", 4, 7),
            c("2026-10-10", "100.04", "Kabum", 3, 7),
            c("2026-12-02", "50.00", "Mercado Livre - Parcela 1/2", null, null)), HOJE);

        assertEquals(List.of(
            new Compra("Kabum", Categoria.COMPRAS, 5, 7, new BigDecimal("100.00"), 2, new BigDecimal("200.00"), "2027-02"),
            new Compra("Mercado Livre", Categoria.COMPRAS, 1, 2, new BigDecimal("50.00"), 1, new BigDecimal("50.00"),
                "2027-01")), resumo.compras());
        assertEquals(new BigDecimal("250.00"), resumo.restante());
        assertEquals(List.of(new MesPrevisto("2027-01", new BigDecimal("150.00")),
            new MesPrevisto("2027-02", new BigDecimal("100.00"))), resumo.proximosMeses());
    }

    @Test
    void separaComprasIguaisNaMesmaLoja() {
        var resumo = Parcelamentos.resumir(List.of(
            c("2026-11-05", "80.00", "Loja", 1, 4), c("2026-11-20", "80.00", "Loja", 1, 4),
            c("2026-12-05", "80.00", "Loja", 2, 4), c("2026-12-20", "80.00", "Loja", 2, 4),
            c("2026-12-08", "300.00", "Loja", 1, 4)), HOJE);
        assertEquals(3, resumo.compras().size());
        assertEquals(new BigDecimal("1220.00"), resumo.restante());
    }

    @Test
    void ignoraQuitadasEParadas() {
        var resumo = Parcelamentos.resumir(List.of(
            c("2026-12-10", "10.00", "Terminou", 3, 3),
            c("2026-08-10", "10.00", "Cancelada", 2, 10),
            c("2026-12-10", "10.00", "À vista", null, null),
            c("2026-12-10", "10.00", "À vista", 1, 1)), HOJE);
        assertEquals(List.of(), resumo.compras());
    }

    @Test
    void limpaONomeSemEstragarOsOutros() {
        assertEquals("Kabum", Parcelamentos.nome("Kabum - Parcela 5/12"));
        assertEquals("Mercadolivre*Loja", Parcelamentos.nome("Mercadolivre*Loja 01/10"));
        assertEquals("Posto 24", Parcelamentos.nome("Posto 24"));
    }
}
