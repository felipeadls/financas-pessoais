package br.com.financas.categoria;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import br.com.financas.extrato.Conta;
import br.com.financas.extrato.Lancamento;

class CategorizadorTest {

    private static Categoria cartao(String descricao, String valor) {
        return sugerir(Conta.CARTAO_CREDITO, descricao, valor);
    }

    private static Categoria conta(String descricao, String valor) {
        return sugerir(Conta.CONTA_CORRENTE, descricao, valor);
    }

    private static Categoria sugerir(Conta conta, String descricao, String valor) {
        return Categorizador.sugerir(
            new Lancamento(conta, LocalDate.of(2026, 12, 1), new BigDecimal(valor), descricao, null));
    }

    @Test
    void reconheceEstabelecimentos() {
        assertEquals(Categoria.APPS_DE_COMIDA, cartao("Ifd*Pizzaria do Zé", "-60"));
        assertEquals(Categoria.RESTAURANTES, cartao("Uber *Eats", "-40"));
        assertEquals(Categoria.CORRIDAS, cartao("Uber *Trip", "-18"));
        assertEquals(Categoria.COMPRAS, cartao("Mercadolivre*3Produtos", "-90"));
        assertEquals(Categoria.MERCADO, conta("Compra no débito - Supermercado São José", "-200"));
        assertEquals(Categoria.SAUDE, cartao("Farmácia Popular", "-30"));
        assertEquals(Categoria.OUTROS, cartao("Barbearia Central", "-45"));
    }

    @Test
    void separaAppsDeComidaUberE99() {
        assertEquals(Categoria.APPS_DE_COMIDA, cartao("IFOOD *RESTAURANTE", "-50"));
        assertEquals(Categoria.APPS_DE_COMIDA, cartao("Dl*Ifood", "-50"));
        assertEquals(Categoria.APPS_DE_COMIDA, conta("Pix enviado - iFood", "-50"));
        assertEquals(Categoria.APPS_DE_COMIDA, cartao("Estorno de \"Ifood\"", "50"));
        assertEquals(Categoria.APPS_DE_COMIDA, cartao("99Food *Lanches", "-30"));
        assertEquals(Categoria.APPS_DE_COMIDA, cartao("Dl*99 Food", "-30"));
        assertEquals(Categoria.CORRIDAS, cartao("Dl*UberRides", "-15"));
        assertEquals(Categoria.CORRIDAS, cartao("99app *99app", "-15"));
        assertEquals(Categoria.CORRIDAS, cartao("99* Pop", "-15"));
        assertEquals(Categoria.OUTROS, cartao("Bazar 1 99", "-15"));
        assertEquals(Categoria.MERCADO, cartao("Mercado Uberlandia", "-15"));
    }

    @Test
    void leCategoriasGravadasAntesDeUberE99FicaremJuntos() {
        assertEquals(Categoria.CORRIDAS, Categoria.ler("UBER"));
        assertEquals(Categoria.CORRIDAS, Categoria.ler("CORRIDAS_99"));
        assertEquals(Categoria.MERCADO, Categoria.ler("MERCADO"));
    }

    @Test
    void naoContaOMesmoDinheiroDuasVezes() {
        assertEquals(Categoria.PAGAMENTO_FATURA, cartao("Pagamento recebido", "900"));
        assertEquals(Categoria.PAGAMENTO_FATURA, conta("Pagamento de fatura", "-900"));
        assertEquals(Categoria.INVESTIMENTOS, conta("Aplicação RDB", "-500"));
        assertEquals(Categoria.ENTRE_CONTAS,
            conta("Valor adicionado na conta por cartão de crédito - Fulano", "100"));
    }

    @Test
    void estornoFicaNaCategoriaDaLoja() {
        assertEquals(Categoria.COMPRAS, cartao("Estorno de \"Amazon\"", "80"));
    }

    @Test
    void pixParaPessoaNaoViraMercado() {
        assertEquals(Categoria.PIX,
            conta("Transferência enviada pelo Pix - João Mercado - •••.123.456-•• - BANCO X", "-50"));
        assertEquals(Categoria.OUTRAS_ENTRADAS,
            conta("Transferência recebida pelo Pix - Ana Lima - •••.123.456-•• - BANCO X", "50"));
    }

    @Test
    void pixNoCreditoFicaSeparado() {
        assertEquals(Categoria.PIX_CREDITO, cartao("Pix no crédito - Mercado do João", "-50"));
        assertEquals(Categoria.PAGAMENTO_FATURA, cartao("Pagamento recebido via Pix", "50"));
    }

    @Test
    void reconheceAssinaturasMesmoComNomesColados() {
        assertEquals(Categoria.ASSINATURAS, cartao("Dl*NETFLIXCOM", "-44.90"));
        assertEquals(Categoria.ASSINATURAS, cartao("PRIMEVIDEOBR", "-19.90"));
        assertEquals(Categoria.ASSINATURAS, conta("Pix automático enviado - Netflix Entretenimento", "-44.90"));
        assertEquals(Categoria.FATURA_PARCELADA, cartao("Parcelamento de Fatura 3/6", "-552.40"));
    }

    @Test
    void agrupaParcelasEPixDaMesmaPessoa() {
        assertEquals("kabum", Categorizador.estabelecimento("Kabum - Parcela 3/10"));
        assertEquals("transferencia enviada pelo pix ana lima",
            Categorizador.estabelecimento("Transferência enviada pelo Pix - Ana Lima - •••.123 - BANCO X (0001)"));
        assertEquals("compra no debito padaria central",
            Categorizador.estabelecimento("Compra no débito - Padaria Central"));
    }
}
