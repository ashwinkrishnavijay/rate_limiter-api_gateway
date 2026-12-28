package com.example.gateway.filter;
import com.example.gateway.entity.Client;
import com.example.gateway.service.AuthService;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.util.List;
public class JwtAuthenticationFilter extends OncePerRequestFilter{
 public static final String CLIENT="gateway.client";
 private final AuthService auth;
 public JwtAuthenticationFilter(AuthService auth){this.auth=auth;}
 @Override protected boolean shouldNotFilter(HttpServletRequest r){String p=r.getServletPath();return !(p.startsWith("/gateway/")||p.equals("/api/usage")||p.equals("/monitoring/usage")||p.startsWith("/monitor/"));}
 @Override protected void doFilterInternal(HttpServletRequest r,HttpServletResponse s,FilterChain chain)throws IOException,ServletException{
  try{
   if(r.getServletPath().startsWith("/monitor/")&&auth.isAdmin(r.getHeader("X-Admin-Key"))){
    SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("admin",null,List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
   }else{
    Client c=auth.authenticate(r.getHeader("X-API-Key"),r.getHeader("Authorization"));r.setAttribute(CLIENT,c);
    SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(c.id(),null,List.of(new SimpleGrantedAuthority("ROLE_USER"))));
   }
  }catch(ResponseStatusException e){s.setStatus(e.getStatusCode().value());s.setContentType("application/json");s.getWriter().write("{\"error\":\"invalid_credentials\",\"status\":401}");return;}
  catch(org.springframework.dao.DataAccessException e){s.setStatus(503);s.setContentType("application/json");s.getWriter().write("{\"error\":\"database_unavailable\"}");return;}
  chain.doFilter(r,s);
 }
}
