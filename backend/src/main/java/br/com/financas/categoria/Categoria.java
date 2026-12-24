package br.com.financas.categoria;

import static br.com.financas.categoria.Categoria.Tipo.ENTRADA;
import static br.com.financas.categoria.Categoria.Tipo.FORA_DO_TOTAL;
import static br.com.financas.categoria.Categoria.Tipo.GASTO;
import static br.com.financas.categoria.Categoria.Tipo.TRANSFERENCIA;

public enum Categoria {
    MERCADO("Mercado", GASTO),
    RESTAURANTES("Restaurantes", GASTO),
    TRANSPORTE("Transporte", GASTO),
    APPS_DE_COMIDA("iFood e 99Food", GASTO),
    CORRIDAS("Uber e 99", GASTO),
    CASA("Casa e contas", GASTO),
    SAUDE("Saúde", GASTO),
    EDUCACAO("Educação", GASTO),
    ASSINATURAS("Assinaturas", GASTO),
    COMPRAS("Compras", GASTO),
    LAZER("Lazer", GASTO),
    OUTROS("Outros gastos", GASTO),

    PIX("Pix enviado", TRANSFERENCIA),
    PIX_CREDITO("Pix no crédito", TRANSFERENCIA),

    SALARIO("Salário", ENTRADA),
    OUTRAS_ENTRADAS("Outras entradas", ENTRADA),

    PAGAMENTO_FATURA("Pagamento de fatura", FORA_DO_TOTAL),
    /** Dívida de uma fatura antiga: as compras dela já foram contadas quando aconteceram. */
    FATURA_PARCELADA("Fatura parcelada", FORA_DO_TOTAL),
    INVESTIMENTOS("Investimentos", FORA_DO_TOTAL),
    ENTRE_CONTAS("Entre minhas contas", FORA_DO_TOTAL);

    /**
     * TRANSFERENCIA aparece com total próprio, sem se misturar aos gastos: um Pix no crédito sai pela conta e
     * também entra na fatura, e somar os dois contaria o mesmo dinheiro duas vezes.
     *
     * <p>FORA_DO_TOTAL evita contar o mesmo dinheiro duas vezes: as compras do cartão já aparecem uma a
     * uma, então o pagamento da fatura não pode somar de novo.
     */
    public enum Tipo { GASTO, TRANSFERENCIA, ENTRADA, FORA_DO_TOTAL }

    private final String nome;
    private final Tipo tipo;

    Categoria(String nome, Tipo tipo) {
        this.nome = nome;
        this.tipo = tipo;
    }

    /** Lê o que está gravado, inclusive de quando Uber e 99 eram categorias separadas. */
    public static Categoria ler(String gravada) {
        return switch (gravada) {
            case "UBER", "CORRIDAS_99" -> CORRIDAS;
            default -> valueOf(gravada);
        };
    }

    public String nome() {
        return nome;
    }

    public Tipo tipo() {
        return tipo;
    }
}
