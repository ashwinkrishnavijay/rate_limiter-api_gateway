package com.example.gateway.controller;
import com.example.gateway.service.*;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.*;
@RestController @Tag(name="Health and discovery")
public class HealthController{
 private final MongoTemplate mongo;
 public HealthController(MongoTemplate mongo){this.mongo=mongo;}
 @GetMapping({"/","/api","/api/"}) public Map<String,Object> home(){return Map.of("application","Rate Limiter + API Gateway","version","2.0","health","/api/health","swagger","/swagger-ui/index.html","demoApiKey",AuthService.DEMO_KEY,"demoLimitPerMinute",5,"tryRoute","GET /gateway/catalog with X-API-Key");}
 @GetMapping("/api/health") public ResponseEntity<Map<String,Object>> health(){try{mongo.getDb().runCommand(new Document("ping",1));return ResponseEntity.ok(Map.of("status","UP","database","UP","version","2.0"));}catch(RuntimeException ex){return ResponseEntity.status(503).body(Map.of("status","DOWN","database","DOWN"));}}
 @GetMapping("/api/routes") public Map<String,Object> routes(){return Map.of("routes",GatewayRoutingService.ROUTES.entrySet().stream().sorted(Map.Entry.comparingByKey()).map(e->Map.of("path","/gateway/"+e.getKey(),"methods",e.getValue())).toList(),"policy","Per-client fixed window shared across routes");}
}
