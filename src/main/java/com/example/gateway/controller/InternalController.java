package com.example.gateway.controller;
import com.example.gateway.service.GatewayRoutingService;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
@Hidden @RestController @RequestMapping("/internal/demo")
public class InternalController {
 private final GatewayRoutingService gateway;
 public InternalController(GatewayRoutingService gateway){this.gateway=gateway;}
 private void check(String token){if(!gateway.validInternal(token))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Internal service only");}
 @GetMapping("/catalog") public Map<String,Object> catalog(@RequestHeader(value="X-Internal-Token",required=false)String t){check(t);return Map.of("service","catalog-service","items",List.of(Map.of("id",1,"name","Notebook"),Map.of("id",2,"name","Pen")));}
 @GetMapping("/products") public List<Map<String,Object>> products(@RequestHeader(value="X-Internal-Token",required=false)String t){check(t);return List.of(Map.of("id",1,"name","Notebook","price",150),Map.of("id",2,"name","Pen","price",20));}
 @GetMapping("/orders") public List<Map<String,Object>> orders(@RequestHeader(value="X-Internal-Token",required=false)String t){check(t);return List.of(Map.of("id",1001,"productId",1,"quantity",2,"status","CONFIRMED"));}
 @GetMapping("/users") public List<Map<String,Object>> users(@RequestHeader(value="X-Internal-Token",required=false)String t){check(t);return List.of(Map.of("id",1,"name","Sample User","role","DEMO"));}
 @GetMapping("/echo") public Map<String,Object> echo(@RequestHeader(value="X-Internal-Token",required=false)String t){check(t);return Map.of("service","echo-service","method","GET");}
 @PostMapping("/echo") public Map<String,Object> post(@RequestHeader(value="X-Internal-Token",required=false)String t,@RequestBody Object body){check(t);return Map.of("service","echo-service","method","POST","body",body);}
}
