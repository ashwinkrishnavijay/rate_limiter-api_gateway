package com.example.gateway.filter;
import com.example.gateway.entity.Client;
import com.example.gateway.service.ApiLogService;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.web.filter.OncePerRequestFilter;
import org.slf4j.*;
import java.io.IOException;
public class ApiLoggingFilter extends OncePerRequestFilter{
 private static final Logger LOG=LoggerFactory.getLogger(ApiLoggingFilter.class);
 private final ApiLogService logs;
 public ApiLoggingFilter(ApiLogService logs){this.logs=logs;}
 @Override protected boolean shouldNotFilter(HttpServletRequest r){return !r.getServletPath().startsWith("/gateway/");}
 @Override protected void doFilterInternal(HttpServletRequest r,HttpServletResponse s,FilterChain chain)throws IOException,ServletException{
  long start=System.nanoTime();int status=500;
  try{chain.doFilter(r,s);status=s.getStatus();}
  finally{
   Client c=(Client)r.getAttribute(JwtAuthenticationFilter.CLIENT);
   try{String path=r.getServletPath();logs.record(c==null?null:c.id(),path.substring(0,Math.min(path.length(),200)),r.getMethod(),status,(System.nanoTime()-start)/1_000_000);}
   catch(RuntimeException ex){LOG.warn("Request audit persistence unavailable");}
  }
 }
}
