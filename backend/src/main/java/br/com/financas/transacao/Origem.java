package br.com.financas.transacao;

public enum Origem {
    ARQUIVO,
    PLUGGY,
    /** Lançado na hora, pelo Apple Pay ou à mão. Vale até o banco enviar a compra oficial. */
    CELULAR
}
