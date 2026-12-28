package com.example.gateway.controller;
import com.example.gateway.dto.*;
import com.example.gateway.entity.Client;
import com.example.gateway.service.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController @RequestMapping("/api/admin/keys") @Tag(name="Administrator") @SecurityRequirement(name="adminKey")
public class AdminController {
 private final AuthService auth;private final AdminService admin;
 public AdminController(AuthService auth,AdminService admin){this.auth=auth;this.admin=admin;}
 @PostMapping @ResponseStatus(HttpStatus.CREATED)
 public Map<String,Object> create(@RequestHeader(value="X-Admin-Key",required=false)String key,@Valid @RequestBody KeyRequest r){auth.requireAdmin(key);return admin.create(r);}
 @GetMapping public List<Client> list(@RequestHeader(value="X-Admin-Key",required=false)String key){auth.requireAdmin(key);return admin.list();}
 @PatchMapping("/{id}/policy") public Client updatePolicy(@RequestHeader(value="X-Admin-Key",required=false)String key,@PathVariable String id,@Valid @RequestBody PolicyRequest r){auth.requireAdmin(key);return admin.policy(id,r);}
 @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
 public void revoke(@RequestHeader(value="X-Admin-Key",required=false)String key,@PathVariable String id){auth.requireAdmin(key);admin.revoke(id);}
}
