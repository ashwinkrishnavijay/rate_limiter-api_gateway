package com.example.gateway.controller;
import com.example.gateway.entity.*;
import com.example.gateway.filter.JwtAuthenticationFilter;
import com.example.gateway.service.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
@RestController @Tag(name="Monitoring") @SecurityRequirement(name="bearerAuth") @SecurityRequirement(name="apiKey") @SecurityRequirement(name="adminKey")
public class MonitoringController{
 private final ApiLogService logs;private final RateLimitService limiter;private final AuthService auth;
 public MonitoringController(ApiLogService logs,RateLimitService limiter,AuthService auth){this.logs=logs;this.limiter=limiter;this.auth=auth;}
 private Client client(HttpServletRequest r){return (Client)r.getAttribute(JwtAuthenticationFilter.CLIENT);}
 private String scope(HttpServletRequest r){if(auth.isAdmin(r.getHeader("X-Admin-Key")))return null;Client c=client(r);if(c==null)throw AuthService.unauthorized();return c.id();}
 private void page(int p,int s){if(p<0||s<1||s>100)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"page >= 0 and size 1–100 required");}
 @GetMapping({"/api/usage","/monitoring/usage"}) public Map<String,Object> usage(HttpServletRequest r){Client c=client(r);if(c==null)throw AuthService.unauthorized();Quota q=limiter.inspect(c);return Map.of("limit",q.limit(),"used",q.used(),"remaining",q.remaining(),"resetEpochSeconds",q.resetEpochSeconds(),"windowSeconds",q.windowSeconds());}
 @GetMapping("/monitor/logs") public Map<String,Object> logs(HttpServletRequest r,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){page(page,size);return logs.list(scope(r),null,page,size);}
 @GetMapping("/monitor/logs/violations") public Map<String,Object> violations(HttpServletRequest r,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){page(page,size);return logs.list(scope(r),429,page,size);}
 @GetMapping("/monitor/stats") public Map<String,Long> stats(HttpServletRequest r){return logs.stats(scope(r));}
}
