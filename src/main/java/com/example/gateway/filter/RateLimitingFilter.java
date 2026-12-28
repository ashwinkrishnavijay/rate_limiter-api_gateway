package com.example.gateway.filter;
import com.example.gateway.entity.*;
import com.example.gateway.service.RateLimitService;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
public class RateLimitingFilter extends OncePerRequestFilter{
 private final RateLimitService limiter;
 public RateLimitingFilter(RateLimitService limiter){this.limiter=limiter;}
 @Override protected boolean shouldNotFilter(HttpServletRequest r){return !r.getServletPath().startsWith("/gateway/");}
 @Override protected void doFilterInternal(HttpServletRequest r,HttpServletResponse s,FilterChain chain)throws IOException,ServletException{
  Client c=(Client)r.getAttribute(JwtAuthenticationFilter.CLIENT);if(c==null){chain.doFilter(r,s);return;}
  Quota q;
  try{q=limiter.consume(c);}catch(org.springframework.dao.DataAccessException|IllegalStateException ex){s.setStatus(503);s.setContentType("application/json");s.getWriter().write("{\"error\":\"quota_unavailable\"}");return;}
  s.setHeader("X-RateLimit-Limit",String.valueOf(q.limit()));s.setHeader("X-RateLimit-Remaining",String.valueOf(q.remaining()));s.setHeader("X-RateLimit-Reset",String.valueOf(q.resetEpochSeconds()));s.setHeader("Cache-Control","no-store");
  if(!q.allowed()){s.setStatus(429);s.setHeader("Retry-After",String.valueOf(limiter.retryAfter(q)));s.setContentType("application/json");s.getWriter().write("{\"error\":\"rate_limit_exceeded\",\"message\":\"Quota exhausted; retry after reset\"}");return;}
  chain.doFilter(r,s);
 }
}
