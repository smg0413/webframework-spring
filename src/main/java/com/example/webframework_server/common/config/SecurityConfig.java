package com.example.webframework_server.common.config;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpSession;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.OAuth2ResourceServerDsl;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.*;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

import java.security.Security;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception{
        http.cors(Customizer.withDefaults())
                .csrf( csrf -> csrf.disable())
                .sessionManagement( session
                        -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .formLogin(form -> form.disable())
                .httpBasic( httpBasic -> httpBasic.disable())
                .logout(  logout -> logout.disable())
                .authorizeHttpRequests( auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/user-account/login", "/user-account/signup"
                                , "/user-account/refresh"// 로그인, 회원가입은 jwt인증 없이 호출할 수 있어야한다.
                                 ).permitAll()
                                .requestMatchers(HttpMethod.GET, "/user-account/signup").permitAll()
                                .requestMatchers(HttpMethod.GET, "/ws-chat").permitAll()
                                .requestMatchers(HttpMethod.GET, "/user-account/check-email").permitAll() // 아이디 중복 체크
                                .requestMatchers(HttpMethod.GET, "/user-account/**").authenticated()
                                .requestMatchers(HttpMethod.PUT, "/user-account/**").authenticated()
                                .requestMatchers(HttpMethod.POST, "/chat-rooms/**").authenticated()
                                .requestMatchers(HttpMethod.GET, "/chat-rooms/**").authenticated()
                                //.requestMatchers(HttpMethod.GET, "/put-avatar").authenticated()
                                .anyRequest().denyAll()
                )
                .oauth2ResourceServer( resource
                        -> resource.jwt((Customizer.withDefaults())));

        return http.build();
    }
}
