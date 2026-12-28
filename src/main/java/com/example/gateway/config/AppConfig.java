package com.example.gateway.config;
import com.example.gateway.repository.*;
import com.example.gateway.service.AuthService;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import java.time.Clock;
@Configuration
public class AppConfig{
 @Bean BCryptPasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder();}
 @Bean Clock clock(){return Clock.systemUTC();}
 @Bean ApplicationRunner initialize(AuthService auth,QuotaRepository quota,ApiLogRepository logs){return args->{quota.initialize();logs.initialize();auth.initialize();};}
}
