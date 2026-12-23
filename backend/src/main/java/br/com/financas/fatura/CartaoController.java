package br.com.financas.fatura;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CartaoController {

    public record CartaoInfo(String nome, BigDecimal limite, BigDecimal disponivel, Instant atualizadoEm) {
    }

    private final CartaoRepository cartoes;

    public CartaoController(CartaoRepository cartoes) {
        this.cartoes = cartoes;
    }

    @GetMapping("/api/cartoes")
    public List<CartaoInfo> listar() {
        return cartoes.findAll().stream()
            .map(c -> new CartaoInfo(c.getNome(), c.getLimite(), c.getDisponivel(), c.getAtualizadoEm()))
            .toList();
    }
}
