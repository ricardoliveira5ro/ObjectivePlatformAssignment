package com.objectiveplatform.services.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {
  
  @Bean
  public UserDetailsService inMemoryUserDetailsService(PasswordEncoder passwordEncoder) {
    UserDetails admin = User.builder()
      .username("admin")
      .password(passwordEncoder.encode("adminpassword"))
      .roles("ADMIN")
      .build();

    UserDetails anna = User.builder()
      .username("Anna")
      .password(passwordEncoder.encode("annapassword"))
      .roles("USER")
      .build();

    UserDetails ben = User.builder()
      .username("Ben")
      .password(passwordEncoder.encode("benpassword"))
      .roles("USER")
      .build();

    return new InMemoryUserDetailsManager(admin, anna, ben);
  }

  @Bean
  public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
    http.csrf(AbstractHttpConfigurer::disable)
      .httpBasic(Customizer.withDefaults())
      .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
      .authorizeHttpRequests((auth) -> auth
        .requestMatchers("/actuator/health/**").permitAll()
        .anyRequest().authenticated());

    return http.build();
  }
}
