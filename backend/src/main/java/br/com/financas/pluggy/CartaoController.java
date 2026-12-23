package br.com.financas.pluggy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CartaoController {

    public record FaturaInfo(LocalDate vencimento, BigDecimal total) {
    }

    public record CartaoInfo(String nome, BigDecimal limite, BigDecimal disponivel, LocalDate vencimento,
                             List<FaturaInfo> faturas) {
    }

    private final CartaoRepository cartoes;
    private final FaturaRepository faturas;

    public CartaoController(CartaoRepository cartoes, FaturaRepository faturas) {
        this.cartoes = cartoes;
        this.faturas = faturas;
    }

    @GetMapping("/api/cartoes")
    public List<CartaoInfo> listar() {
        List<Fatura> todas = faturas.findAllByOrderByVencimentoDesc();
        return cartoes.findAll().stream()
            .map(c -> new CartaoInfo(c.getNome(), c.getLimite(), c.getDisponivel(), c.getVencimento(),
                todas.stream().filter(f -> f.getCartao().equals(c.getId()))
                    .map(f -> new FaturaInfo(f.getVencimento(), f.getTotal())).toList()))
            .toList();
    }
}
