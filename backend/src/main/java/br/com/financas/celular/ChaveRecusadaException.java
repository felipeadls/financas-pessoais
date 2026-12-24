package br.com.financas.celular;

public class ChaveRecusadaException extends RuntimeException {

    public ChaveRecusadaException() {
        super("Chave recusada. Crie outra na aba Banco do app e atualize o atalho.");
    }
}
