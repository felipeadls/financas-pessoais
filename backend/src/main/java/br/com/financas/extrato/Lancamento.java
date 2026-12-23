package br.com.financas.extrato;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Um lançamento já no formato único do sistema, venha de OFX, CSV ou (no futuro) do Open Finance.
 *
 * @param idBanco identificador dado pelo banco; null quando o arquivo não traz
 * @param valor   negativo quando o dinheiro sai, positivo quando entra
 * @param proprio true quando quem paga e quem recebe são a mesma pessoa
 * @param pendente true enquanto o banco pode mudar ou retirar, como uma compra em fatura aberta
 * @param fatura  vencimento da fatura fechada em que entrou, ou null
 * @param parcela número da parcela, ou null se não for parcelado
 */
public record Lancamento(Conta conta, LocalDate data, BigDecimal valor, String descricao, String idBanco,
                         boolean proprio, boolean pendente, Integer parcela, Integer totalParcelas,
                         LocalDate fatura) {

    public Lancamento(Conta conta, LocalDate data, BigDecimal valor, String descricao, String idBanco,
                      boolean proprio, boolean pendente, Integer parcela, Integer totalParcelas) {
        this(conta, data, valor, descricao, idBanco, proprio, pendente, parcela, totalParcelas, null);
    }

    public Lancamento(Conta conta, LocalDate data, BigDecimal valor, String descricao, String idBanco,
                      boolean proprio) {
        this(conta, data, valor, descricao, idBanco, proprio, false, null, null);
    }

    public Lancamento(Conta conta, LocalDate data, BigDecimal valor, String descricao, String idBanco) {
        this(conta, data, valor, descricao, idBanco, false, false, null, null);
    }
}
