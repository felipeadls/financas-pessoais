package br.com.financas.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

import br.com.financas.usuario.UsuarioService;

@Configuration
public class SecurityConfig {

    private static final int LOGIN_BLOQUEADO = 423;

    @Bean
    SecurityFilterChain seguranca(HttpSecurity http, UsuarioService usuarios) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/login", "/api/cadastro", "/api/agendamento/sincronizar",
                    "/api/celular/compras").permitAll() // esta confere a chave do iPhone
                .requestMatchers("/api/**").authenticated()
                .anyRequest().permitAll()) // só a tela (HTML, CSS e JS); os dados ficam em /api
            .formLogin(form -> form
                .loginPage("/")
                .loginProcessingUrl("/api/login")
                .successHandler((req, res, autenticacao) -> {
                    usuarios.entrou(autenticacao.getName());
                    res.setStatus(204);
                })
                .failureHandler((req, res, erro) -> {
                    if (erro instanceof BadCredentialsException) {
                        usuarios.senhaErrada(req.getParameter("username"));
                    }
                    res.setStatus(erro instanceof LockedException ? LOGIN_BLOQUEADO : 401);
                }))
            .logout(logout -> logout
                .logoutUrl("/api/logout")
                .logoutSuccessHandler((req, res, autenticacao) -> res.setStatus(204)))
            .exceptionHandling(e -> e
                .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            // O cookie de sessão é SameSite=strict (application.properties), então outro site
            // não consegue fazer requisições autenticadas em seu nome.
            .csrf(csrf -> csrf.disable());
        return http.build();
    }

    @Bean
    static PasswordEncoder codificadorDeSenha() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
