package br.com.financas.categoria;

import static br.com.financas.categoria.Categoria.Tipo.ENTRADA;
import static br.com.financas.categoria.Categoria.Tipo.FORA_DO_TOTAL;
import static br.com.financas.categoria.Categoria.Tipo.GASTO;

public enum Categoria {
    MERCADO("Mercado", GASTO),
    RESTAURANTES("Restaurantes e delivery", GASTO),
    TRANSPORTE("Transporte", GASTO),
    CASA("Casa e contas", GASTO),
    SAUDE("Saúde", GASTO),
    EDUCACAO("Educação", GASTO),
    ASSINATURAS("Assinaturas", GASTO),
    COMPRAS("Compras", GASTO),
    LAZER("Lazer", GASTO),
    PIX("Pix e transferências", GASTO),
    OUTROS("Outros gastos", GASTO),

    SALARIO("Salário", ENTRADA),
    OUTRAS_ENTRADAS("Outras entradas", ENTRADA),

    PAGAMENTO_FATURA("Pagamento de fatura", FORA_DO_TOTAL),
    INVESTIMENTOS("Investimentos", FORA_DO_TOTAL),
    ENTRE_CONTAS("Entre minhas contas", FORA_DO_TOTAL);

    /**
     * FORA_DO_TOTAL evita contar o mesmo dinheiro duas vezes: as compras do cartão já aparecem uma a
     * uma, então o pagamento da fatura não pode somar de novo.
     */
    public enum Tipo { GASTO, ENTRADA, FORA_DO_TOTAL }

    private final String nome;
    private final Tipo tipo;

    Categoria(String nome, Tipo tipo) {
        this.nome = nome;
        this.tipo = tipo;
    }

    public String nome() {
        return nome;
    }

    public Tipo tipo() {
        return tipo;
    }
}
