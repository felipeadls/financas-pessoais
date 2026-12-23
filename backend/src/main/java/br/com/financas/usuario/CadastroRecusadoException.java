package br.com.financas.usuario;

/** A mensagem é mostrada na tela. */
public class CadastroRecusadoException extends RuntimeException {

    public CadastroRecusadoException(String mensagem) {
        super(mensagem);
    }
}
