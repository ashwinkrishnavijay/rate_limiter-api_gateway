package com.example.gateway.config;
import com.example.gateway.filter.*;
import com.example.gateway.service.*;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
@Configuration
public class SecurityConfig{
 @Bean SecurityFilterChain securityFilterChain(HttpSecurity http,AuthService auth,RateLimitService limiter,ApiLogService logs)throws Exception{
  JwtAuthenticationFilter jwt=new JwtAuthenticationFilter(auth);
  RateLimitingFilter quota=new RateLimitingFilter(limiter);
  ApiLoggingFilter audit=new ApiLoggingFilter(logs);
  return http.csrf(c->c.disable()).sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
   .requestCache(c->c.disable()).formLogin(c->c.disable()).httpBasic(c->c.disable())
   .authorizeHttpRequests(a->a.requestMatchers("/gateway/**","/api/usage","/monitoring/usage","/monitor/**").authenticated().anyRequest().permitAll())
   .addFilterBefore(jwt,UsernamePasswordAuthenticationFilter.class)
   .addFilterBefore(audit,JwtAuthenticationFilter.class)
   .addFilterAfter(quota,JwtAuthenticationFilter.class)
   .build();
 }
}
