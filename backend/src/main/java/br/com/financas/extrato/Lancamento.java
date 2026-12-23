package br.com.financas.extrato;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Um lançamento já no formato único do sistema, venha de OFX, CSV ou (no futuro) do Open Finance.
 *
 * @param idBanco identificador dado pelo banco; null quando o arquivo não traz
 * @param valor   negativo quando o dinheiro sai, positivo quando entra
 */
public record Lancamento(Conta conta, LocalDate data, BigDecimal valor, String descricao, String idBanco) {
}
