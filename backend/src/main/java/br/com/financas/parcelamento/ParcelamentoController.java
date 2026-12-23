package br.com.financas.parcelamento;

import java.time.LocalDate;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.financas.categoria.Categoria;
import br.com.financas.extrato.Conta;
import br.com.financas.parcelamento.Parcelamentos.Cobranca;
import br.com.financas.transacao.TransacaoRepository;

@RestController
public class ParcelamentoController {

    private static final int MESES_ANALISADOS = 13;

    private final TransacaoRepository transacoes;

    public ParcelamentoController(TransacaoRepository transacoes) {
        this.transacoes = transacoes;
    }

    @GetMapping("/api/parcelamentos")
    public Parcelamentos.Resumo listar() {
        LocalDate hoje = LocalDate.now();
        List<Cobranca> cobrancas = transacoes
            .findByDataBetweenOrderByDataDescIdDesc(hoje.minusMonths(MESES_ANALISADOS), hoje).stream()
            .filter(t -> t.getConta() == Conta.CARTAO_CREDITO && t.getValor().signum() < 0
                && t.getCategoria().tipo() == Categoria.Tipo.GASTO)
            .map(t -> new Cobranca(t.getData(), t.getValor().negate(), t.getDescricao(), t.getParcela(),
                t.getTotalParcelas(), t.getCategoria()))
            .toList();
        return Parcelamentos.resumir(cobrancas, hoje);
    }
}
