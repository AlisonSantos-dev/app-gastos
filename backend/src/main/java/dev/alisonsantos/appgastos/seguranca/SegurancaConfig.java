package dev.alisonsantos.appgastos.seguranca;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

/**
 * A configuração de segurança do app.
 *
 * STATELESS (sem sessão): o servidor não guarda "quem está logado". Cada
 * requisição traz o token no cabeçalho Authorization: Bearer <token>, e o
 * Spring Security confere a assinatura e a validade dele a cada vez.
 *
 * QUEM ACESSA O QUÊ:
 *   POST /api/auth/login    qualquer um (é o login)
 *   /actuator/health        qualquer um (o "estou vivo" do servidor)
 *   /api/auth/**            qualquer usuário logado (ver a si mesmo, trocar a senha)
 *   /api/eu/**              qualquer usuário logado: a área do membro, só com o que é dele
 *   /api/**                 só ADMIN
 *   o resto                 ninguém
 *
 * CORS: o navegador só deixa o frontend (http://localhost:4200) chamar a
 * API (http://localhost:8080) se a API disser que aceita aquela origem.
 * As origens aceitas ficam no CorsConfig.
 */
@Configuration
@EnableConfigurationProperties(SegurancaProperties.class)
public class SegurancaConfig {

    /** HS256 exige uma chave de pelo menos 256 bits (32 bytes). */
    private static final int TAMANHO_MINIMO_SEGREDO = 32;

    @Bean
    public SecurityFilterChain filtroDeSeguranca(HttpSecurity http, RespostasDeSeguranca respostas) throws Exception {
        http
                // CSRF protege sessões com cookie. Com token no cabeçalho, ele não se aplica.
                .csrf(csrf -> csrf.disable())
                // Usa as origens do CorsConfig. Precisa vir antes da autorização:
                // a "pergunta" do navegador (OPTIONS) não leva token.
                .cors(Customizer.withDefaults())
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(regras -> regras
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        // "Esqueci minha senha" e o link do e-mail: quem usa ainda não tem login
                        .requestMatchers(HttpMethod.POST, "/api/auth/esqueci-senha", "/api/auth/definir-senha").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/link-senha").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        // A página de erro interna do Spring (senão um 404 viraria 401)
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/api/auth/**").authenticated()
                        // A área do membro: qualquer usuário logado, vendo só o que é dele
                        .requestMatchers("/api/eu/**").authenticated()
                        .requestMatchers("/api/**").hasRole("ADMIN")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(servidor -> servidor
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(conversorDePermissoes()))
                        .authenticationEntryPoint(respostas)
                        .accessDeniedHandler(respostas))
                .exceptionHandling(erros -> erros
                        .authenticationEntryPoint(respostas)
                        .accessDeniedHandler(respostas));
        return http.build();
    }

    /**
     * O BCrypt: o algoritmo que transforma a senha em hash. Ele é LENTO de
     * propósito (cerca de 0,1 s por senha), o que é imperceptível num login,
     * mas torna inviável testar milhões de senhas para descobrir uma.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Assina os tokens (no login). */
    @Bean
    public JwtEncoder jwtEncoder(SegurancaProperties properties) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(chave(properties)));
    }

    /** Confere os tokens (a cada requisição). */
    @Bean
    public JwtDecoder jwtDecoder(SegurancaProperties properties) {
        return NimbusJwtDecoder.withSecretKey(chave(properties)).macAlgorithm(MacAlgorithm.HS256).build();
    }

    /**
     * Transforma a claim "perfil" do token na permissão do Spring:
     * "ADMIN" vira ROLE_ADMIN, que é o que o hasRole("ADMIN") confere.
     */
    private JwtAuthenticationConverter conversorDePermissoes() {
        JwtGrantedAuthoritiesConverter permissoes = new JwtGrantedAuthoritiesConverter();
        permissoes.setAuthoritiesClaimName("perfil");
        permissoes.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(permissoes);
        return conversor;
    }

    private SecretKey chave(SegurancaProperties properties) {
        byte[] bytes = properties.jwtSegredo().getBytes(StandardCharsets.UTF_8);
        if (bytes.length < TAMANHO_MINIMO_SEGREDO) {
            throw new IllegalStateException("JWT_SECRET precisa ter pelo menos " + TAMANHO_MINIMO_SEGREDO
                    + " caracteres. Gere um novo (ver o README).");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }
}
