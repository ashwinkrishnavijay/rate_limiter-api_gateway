package com.example.gateway;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import java.util.Map;
@SpringBootApplication(exclude=UserDetailsServiceAutoConfiguration.class)
public class ApiGatewayApplication {
 public static void main(String[] args) {
  SpringApplication app=new SpringApplication(ApiGatewayApplication.class);
  app.setDefaultProperties(Map.of(
   "server.port",System.getenv().getOrDefault("PORT","8080"),
   "spring.data.mongodb.uri",System.getenv().getOrDefault("MONGODB_URI","mongodb://localhost:27017/rate_gateway"),
   "spring.jackson.default-property-inclusion","non_null",
   "server.error.include-message","never",
   "springdoc.swagger-ui.try-it-out-enabled","true",
   "spring.data.mongodb.auto-index-creation","false"));
  app.run(args);
 }
}
