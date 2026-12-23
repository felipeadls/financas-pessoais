package br.com.financas.extrato;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

class LeitorExtratoTest {

    private static List<Lancamento> ler(String texto) {
        return LeitorExtrato.ler(texto.getBytes(StandardCharsets.UTF_8));
    }

    private static String ofx(String tipo, String lancamentos) {
        return "OFXHEADER:100\nDATA:OFXSGML\n\n<OFX>\n<" + tipo + ">\n<BANKTRANLIST>\n"
            + lancamentos + "\n</BANKTRANLIST>\n</" + tipo + ">\n</OFX>";
    }

    @Test
    void leOfxDaConta() {
        var lancamentos = ler(ofx("BANKMSGSRSV1", """
            <STMTTRN>
            <TRNTYPE>DEBIT</TRNTYPE>
            <DTPOSTED>20261205000000[-3:BRT]</DTPOSTED>
            <TRNAMT>-45.90</TRNAMT>
            <FITID>abc-1</FITID>
            <MEMO>Compra no débito - Padaria &amp; Cia</MEMO>
            </STMTTRN>"""));

        assertEquals(List.of(new Lancamento(Conta.CONTA_CORRENTE, LocalDate.of(2026, 12, 5),
            new BigDecimal("-45.90"), "Compra no débito - Padaria & Cia", "abc-1")), lancamentos);
    }

    @Test
    void leOfxSemTagsDeFechamentoEmWindows1252() {
        String texto = ofx("CREDITCARDMSGSRSV1", """
            <STMTTRN>
            <DTPOSTED>20261201
            <TRNAMT>-10,5
            <FITID>000
            <MEMO>Açaí
            <STMTTRN>
            <DTPOSTED>20261202
            <TRNAMT>-1.234,56
            <MEMO>Loja""");
        var lancamentos = LeitorExtrato.ler(texto.getBytes(Charset.forName("windows-1252")));

        assertEquals(2, lancamentos.size());
        assertEquals(new Lancamento(Conta.CARTAO_CREDITO, LocalDate.of(2026, 12, 1),
            new BigDecimal("-10.50"), "Açaí", null), lancamentos.get(0));
        assertEquals(new BigDecimal("-1234.56"), lancamentos.get(1).valor());
    }

    @Test
    void leCsvDaConta() {
        var lancamentos = ler("""
            Data,Valor,Identificador,Descrição
            05/12/2026,-45.90,abc-1,"Compra no débito - Loja, Filial 2"
            06/12/2026,3200.00,abc-2,Transferência Recebida
            """);

        assertEquals("Compra no débito - Loja, Filial 2", lancamentos.get(0).descricao());
        assertEquals(new BigDecimal("3200.00"), lancamentos.get(1).valor());
        assertEquals("abc-2", lancamentos.get(1).idBanco());
    }

    @Test
    void inverteOSinalDaFaturaEmCsv() {
        var lancamentos = ler("""
            date,title,amount
            2026-12-03,Ifood,52.30
            2026-12-04,Pagamento recebido,-900.00
            """);

        assertEquals(Conta.CARTAO_CREDITO, lancamentos.get(0).conta());
        assertEquals(new BigDecimal("-52.30"), lancamentos.get(0).valor());
        assertEquals(new BigDecimal("900.00"), lancamentos.get(1).valor());
    }

    @Test
    void explicaQuandoNaoConsegueLer() {
        assertTrue(assertThrows(ArquivoInvalidoException.class, () -> ler("%PDF-1.7")).getMessage().contains("OFX"));
        assertThrows(ArquivoInvalidoException.class, () -> ler("a,b\n1,2"));
        assertThrows(ArquivoInvalidoException.class, () -> ler("date,title,amount\n2026-13-01,Loja,1"));
        assertThrows(ArquivoInvalidoException.class, () -> ler("date,title,amount\n"));
        assertThrows(ArquivoInvalidoException.class, () -> ler(""));
    }

    @Test
    void mesmaChaveEmOfxECsv() {
        var ofx = ler(ofx("CREDITCARDMSGSRSV1",
            "<STMTTRN><DTPOSTED>20261203<TRNAMT>-52.30<FITID>xyz<MEMO>Ifood</STMTTRN>"));
        var csv = ler("date,title,amount\n2026-12-03,Ifood,52.3");
        assertEquals(ChaveUnica.gerar(ofx), ChaveUnica.gerar(csv));
    }

    @Test
    void comprasIguaisNoMesmoDiaTemChavesDiferentesEEstaveis() {
        String texto = "date,title,amount\n2026-12-03,Cafe,6.00\n2026-12-03,Cafe,6.00";
        var chaves = ChaveUnica.gerar(ler(texto));
        assertNotEquals(chaves.get(0), chaves.get(1));
        assertEquals(chaves, ChaveUnica.gerar(ler(texto)));
    }
}
