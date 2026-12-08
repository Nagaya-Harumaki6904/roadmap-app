package com.liptodon6904.roadmap_app.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
@EnableWebSecurity
public class SecurityConfig {
    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http
    ) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        // 静的ファイル
                        .requestMatchers(
                                "/css/**",
                                "/js/**",
                                "/images/**"
                        ).permitAll()

                        // 管理者専用ページ
                        .requestMatchers("/admin/**")
                        .hasRole("ADMIN")

                        // 一般公開ページ
                        .requestMatchers(
                                HttpMethod.GET,
                                "/",
                                "/tasks",
                                "/tasks/{id}"
                        ).permitAll()

                        // 応援API
                        .requestMatchers(
                                HttpMethod.POST,
                                "/tasks/{id}/cheer"
                        ).permitAll()

                        // その他のアクセス
                        .anyRequest().hasRole("ADMIN")
                )
                // ログイン
                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .defaultSuccessUrl("/tasks", true)
                        .permitAll()
                )
                // ログアウト
                .logout(logout -> logout
                        .logoutSuccessUrl("/tasks")
                        .permitAll()
                );
        return http.build();
    }
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
