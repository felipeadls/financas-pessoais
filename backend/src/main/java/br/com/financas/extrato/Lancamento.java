package br.com.financas.extrato;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Um lançamento já no formato único do sistema, venha de OFX, CSV ou (no futuro) do Open Finance.
 *
 * @param idBanco identificador dado pelo banco; null quando o arquivo não traz
 * @param valor   negativo quando o dinheiro sai, positivo quando entra
 * @param proprio true quando quem paga e quem recebe são a mesma pessoa
 */
public record Lancamento(Conta conta, LocalDate data, BigDecimal valor, String descricao, String idBanco,
                         boolean proprio) {

    public Lancamento(Conta conta, LocalDate data, BigDecimal valor, String descricao, String idBanco) {
        this(conta, data, valor, descricao, idBanco, false);
    }
}
