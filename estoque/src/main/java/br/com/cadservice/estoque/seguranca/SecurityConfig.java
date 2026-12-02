package br.com.cadservice.estoque.seguranca;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /**
     * BCrypt: mesma funcao usada para gerar o hash que fica na coluna
     * senha_hash. Nunca comparamos senha em texto puro.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                // Pagina de login e arquivos estaticos (css/js) qualquer um acessa.
                .requestMatchers("/login", "/css/**", "/js/**", "/webjars/**").permitAll()
                // "Cadastros de apoio" e gestao de usuarios: so ADMIN.
                // (as telas de cadastro em si vêm nas proximas etapas; a regra
                // de acesso por perfil ja fica pronta aqui, na rota /usuarios/**)
                .requestMatchers("/usuarios/**").hasRole("ADMIN")
                // Qualquer outra pagina exige estar logado (ADMIN ou OPERADOR).
                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/", true)
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?saiu")
                .permitAll()
            );
        return http.build();
    }
}
