package br.com.financas.extrato;

/** A mensagem é mostrada na tela, então diz o que fazer. */
public class ArquivoInvalidoException extends RuntimeException {

    public ArquivoInvalidoException(String mensagem) {
        super(mensagem);
    }
}
