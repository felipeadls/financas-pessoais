package br.com.financas.extrato;

import java.util.List;

/** Ponto de entrada da leitura: descobre o formato pelo conteúdo, não pela extensão. */
public final class LeitorExtrato {

    private LeitorExtrato() {
    }

    public static List<Lancamento> ler(byte[] conteudo) {
        String texto = Texto.decodificar(conteudo);
        if (texto.startsWith("%PDF")) {
            throw new ArquivoInvalidoException("PDF não é aceito. No app do banco, exporte em OFX ou CSV.");
        }
        List<Lancamento> lancamentos = texto.toUpperCase().contains("<OFX>")
            ? LeitorOfx.ler(texto)
            : LeitorCsv.ler(texto);
        if (lancamentos.isEmpty()) {
            throw new ArquivoInvalidoException("O arquivo não tem nenhum lançamento.");
        }
        return lancamentos;
    }
}
