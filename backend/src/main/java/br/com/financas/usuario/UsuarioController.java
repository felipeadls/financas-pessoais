package br.com.financas.usuario;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Endereços públicos: funcionam antes do login. */
@RestController
@RequestMapping("/api/cadastro")
public class UsuarioController {

    public record Situacao(boolean aberto) {
    }

    public record NovoUsuario(String email, String senha) {
    }

    public record Erro(String mensagem) {
    }

    private final UsuarioService usuarios;

    public UsuarioController(UsuarioService usuarios) {
        this.usuarios = usuarios;
    }

    @GetMapping
    public Situacao situacao() {
        return new Situacao(usuarios.cadastroAberto());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cadastrar(@RequestBody NovoUsuario novo) {
        usuarios.cadastrar(novo.email(), novo.senha());
    }

    @ExceptionHandler(CadastroRecusadoException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Erro recusado(CadastroRecusadoException e) {
        return new Erro(e.getMessage());
    }
}
