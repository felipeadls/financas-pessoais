package br.com.financas.extrato;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;

public final class Texto {

    private Texto() {
    }

    /** Lê como UTF-8 e, se não for válido, como Windows-1252 (comum em OFX antigos). */
    static String decodificar(byte[] conteudo) {
        String texto;
        try {
            texto = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(conteudo)).toString();
        } catch (CharacterCodingException e) {
            texto = new String(conteudo, Charset.forName("windows-1252"));
        }
        return texto.startsWith("\uFEFF") ? texto.substring(1) : texto;
    }

    /** "Padaria São João*123" vira "padaria sao joao 123". */
    public static String normalizar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "")
            .toLowerCase()
            .replaceAll("[^a-z0-9]+", " ")
            .strip();
    }

    /** Aceita 1234.56, 1.234,56, 1,234.56 e -R$ 10,00. O último separador é o decimal. */
    static BigDecimal valor(String texto) {
        String limpo = texto.replace('\u2212', '-').replaceAll("[^0-9,.\\-]", "");
        if (limpo.lastIndexOf(',') > limpo.lastIndexOf('.')) {
            limpo = limpo.replace(".", "").replace(',', '.');
        } else {
            limpo = limpo.replace(",", "");
        }
        return new BigDecimal(limpo).setScale(2, RoundingMode.HALF_UP);
    }
}
