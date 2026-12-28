package com.example.gateway.controller;
import com.example.gateway.dto.*;
import com.example.gateway.service.AuthService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController @RequestMapping("/auth") @Tag(name="Authentication")
public class AuthController{
 private final AuthService auth;
 public AuthController(AuthService auth){this.auth=auth;}
 @PostMapping("/register") @ResponseStatus(HttpStatus.CREATED)
 public Map<String,Object> register(@Valid @RequestBody AuthRequest req){return auth.register(req);}
 @PostMapping("/login")
 public AuthResponse login(@Valid @RequestBody AuthRequest req){return auth.login(req);}
}
