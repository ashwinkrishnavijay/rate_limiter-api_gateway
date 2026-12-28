package com.example.gateway.controller;
import com.example.gateway.service.GatewayRoutingService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/gateway") @Tag(name="Gateway Routes") @SecurityRequirement(name="apiKey") @SecurityRequirement(name="bearerAuth")
public class GatewayController{
 private final GatewayRoutingService routing;
 public GatewayController(GatewayRoutingService routing){this.routing=routing;}
 @GetMapping("/catalog") public ResponseEntity<byte[]> catalog(HttpServletRequest r){return routing.route("catalog","GET",null,r.getLocalPort());}
 @GetMapping("/products") public ResponseEntity<byte[]> products(HttpServletRequest r){return routing.route("products","GET",null,r.getLocalPort());}
 @GetMapping("/orders") public ResponseEntity<byte[]> orders(HttpServletRequest r){return routing.route("orders","GET",null,r.getLocalPort());}
 @GetMapping("/users") public ResponseEntity<byte[]> users(HttpServletRequest r){return routing.route("users","GET",null,r.getLocalPort());}
 @GetMapping("/echo") public ResponseEntity<byte[]> echo(HttpServletRequest r){return routing.route("echo","GET",null,r.getLocalPort());}
 @PostMapping(value="/echo",consumes=MediaType.APPLICATION_JSON_VALUE) public ResponseEntity<byte[]> echo(@RequestBody byte[] body,HttpServletRequest r){return routing.route("echo","POST",body,r.getLocalPort());}
}
