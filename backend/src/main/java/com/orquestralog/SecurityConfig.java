package com.orquestralog;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.*;

@Configuration @EnableMethodSecurity
class SecurityConfig {
    @Bean UserDetailsService users(@Value("${app.admin-password}") String admin,
        @Value("${app.operator-password}") String operator, @Value("${app.viewer-password}") String viewer) {
        if (List.of(admin, operator, viewer).stream().anyMatch(s -> s.length()<12))
            throw new IllegalArgumentException("Configure senhas com pelo menos 12 caracteres.");
        var encoder = new BCryptPasswordEncoder();
        return new InMemoryUserDetailsManager(
            User.withUsername("admin").password("{bcrypt}"+encoder.encode(admin)).roles("ADMIN").build(),
            User.withUsername("operador").password("{bcrypt}"+encoder.encode(operator)).roles("OPERATOR").build(),
            User.withUsername("consulta").password("{bcrypt}"+encoder.encode(viewer)).roles("VIEWER").build());
    }
    @Bean SecurityFilterChain security(HttpSecurity http) throws Exception {
        return http
            .cors(Customizer.withDefaults())
            // API JSON sem cookies/sessão; Authorization é enviado explicitamente pelo frontend.
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(a -> a
                .requestMatchers(HttpMethod.OPTIONS,"/**").permitAll()
                .requestMatchers("/api/**").authenticated()
                .requestMatchers("/actuator/health","/","/index.html","/assets/**","/favicon.svg").permitAll()
                .anyRequest().denyAll())
            .httpBasic(b -> b.authenticationEntryPoint((req,res,ex) -> {
                res.setStatus(401); res.setContentType("application/problem+json;charset=UTF-8");
                res.getWriter().write("{\"title\":\"Não autenticado\",\"status\":401,\"detail\":\"Confira o usuário e a senha.\"}");
            }))
            .headers(h -> h.contentSecurityPolicy(c -> c.policyDirectives(
                "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; connect-src 'self'; frame-ancestors 'none'; base-uri 'self'; form-action 'self'")))
            .build();
    }
    @Bean CorsConfigurationSource cors(@Value("${app.cors-origin}") String origin) {
        var config = new CorsConfiguration(); config.setAllowedOrigins(List.of(origin));
        config.setAllowedMethods(List.of("GET","POST","PUT","PATCH","OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization","Content-Type"));
        var source = new UrlBasedCorsConfigurationSource(); source.registerCorsConfiguration("/api/**",config); return source;
    }
}
