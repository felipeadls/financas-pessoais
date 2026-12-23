package br.com.financas.extrato;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * Gera a chave que impede o mesmo lançamento de entrar duas vezes.
 *
 * <p>Na conta, usa o identificador do banco. No cartão, usa data + valor + descrição, porque o CSV
 * da fatura não traz identificador e a chave precisa ser a mesma em OFX e CSV. Lançamentos idênticos
 * no mesmo arquivo (dois cafés iguais no mesmo dia) são numerados, então os dois são mantidos.
 */
public final class ChaveUnica {

    private ChaveUnica() {
    }

    /** Devolve uma chave por lançamento, na mesma ordem da lista. */
    public static List<String> gerar(List<Lancamento> lancamentos) {
        Map<String, Integer> repeticoes = new HashMap<>();
        return lancamentos.stream()
            .map(ChaveUnica::base)
            .map(base -> hash(base + "|" + repeticoes.merge(base, 1, Integer::sum)))
            .toList();
    }

    private static String base(Lancamento l) {
        String identidade = l.conta() == Conta.CONTA_CORRENTE && l.idBanco() != null
            ? "id:" + l.idBanco()
            : l.data() + "|" + Texto.normalizar(l.descricao());
        return l.conta() + "|" + identidade + "|" + l.valor().toPlainString();
    }

    private static String hash(String texto) {
        try {
            byte[] resumo = MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumo);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
