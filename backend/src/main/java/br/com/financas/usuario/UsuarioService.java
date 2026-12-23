package br.com.financas.usuario;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UsuarioService implements UserDetailsService {

    private static final int TENTATIVAS = 5;
    private static final Duration BLOQUEIO = Duration.ofMinutes(15);

    private final UsuarioRepository usuarios;
    private final PasswordEncoder codificador;

    public UsuarioService(UsuarioRepository usuarios, PasswordEncoder codificador) {
        this.usuarios = usuarios;
        this.codificador = codificador;
    }

    @Transactional(readOnly = true)
    public boolean cadastroAberto() {
        return usuarios.findById(Usuario.ID_DO_DONO).isEmpty();
    }

    @Transactional
    public void cadastrar(String email, String senha) {
        if (!cadastroAberto()) {
            throw new CadastroRecusadoException("Este sistema já tem um dono cadastrado. Entre com o e-mail e a senha dele.");
        }
        if (email == null || email.length() > 254 || !email.strip().matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new CadastroRecusadoException("Informe um e-mail válido.");
        }
        if (senha == null || senha.length() < 10) {
            throw new CadastroRecusadoException("A senha precisa ter pelo menos 10 caracteres.");
        }
        // Limite do BCrypt, o algoritmo que cifra a senha
        if (senha.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new CadastroRecusadoException("A senha é longa demais. Use até 72 caracteres.");
        }
        usuarios.save(new Usuario(normalizar(email), codificador.encode(senha)));
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        Usuario usuario = usuarios.findByEmail(normalizar(email))
            .orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado"));
        return User.withUsername(usuario.getEmail())
            .password(usuario.getSenhaCifrada())
            .roles("DONO")
            .accountLocked(usuario.estaBloqueado(Instant.now()))
            .build();
    }

    @Transactional
    public void senhaErrada(String email) {
        usuarios.findByEmail(normalizar(email))
            .ifPresent(u -> u.registrarFalha(TENTATIVAS, Instant.now().plus(BLOQUEIO)));
    }

    @Transactional
    public void entrou(String email) {
        usuarios.findByEmail(normalizar(email)).ifPresent(Usuario::zerarFalhas);
    }

    private static String normalizar(String email) {
        return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
    }
}
