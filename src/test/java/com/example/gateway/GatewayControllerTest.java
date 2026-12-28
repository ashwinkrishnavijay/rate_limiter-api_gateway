package com.example.gateway;
import com.example.gateway.dto.AuthRequest;
import com.example.gateway.entity.*;
import com.example.gateway.filter.*;
import com.example.gateway.repository.*;
import com.example.gateway.security.*;
import com.example.gateway.service.*;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.*;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;
class GatewayControllerTest {
 static final Clock CLOCK=Clock.fixed(Instant.ofEpochSecond(120),ZoneOffset.UTC);
 static final Client CLIENT=new Client("one","One",5,60,true,"USER");
 static class Counters extends QuotaRepository {
  final Map<String,AtomicLong> counts=new ConcurrentHashMap<>();
  Counters(){super(null);}
  String key(String id,long w,int len){return id+":"+w+":"+len;}
  @Override public long increment(String id,long w,int len){return counts.computeIfAbsent(key(id,w,len),k->new AtomicLong()).incrementAndGet();}
  @Override public long read(String id,long w,int len){return counts.getOrDefault(key(id,w,len),new AtomicLong()).get();}
 }
 static class Clients extends ClientRepository{
  Map<String,Client> values=new HashMap<>();Map<String,String> passwords=new HashMap<>();
  Clients(){super(null);}
  @Override public Optional<Client> find(String id){return Optional.ofNullable(values.get(id));}
  @Override public void ensure(String id,String name,int limit,int seconds,String role){values.putIfAbsent(id,new Client(id,name,limit,seconds,true,role));}
  @Override public Optional<String> passwordHash(String id){return Optional.ofNullable(passwords.get(id));}
  @Override public void insertAccount(String id,String name,String hash){passwords.put(id,hash);}
 }
 @AfterEach void clear(){SecurityContextHolder.clearContext();}
 @Test void windowBoundaries(){assertEquals(0,RateLimitService.windowStart(59,60));assertEquals(60,RateLimitService.windowStart(60,60));assertEquals(120,RateLimitService.windowStart(120,60));assertEquals(110,RateLimitService.windowStart(119,10));}
 @Test void deterministicHash(){assertEquals(64,Secrets.hash("secret").length());assertNotEquals("secret",Secrets.hash("secret"));assertEquals(Secrets.hash("secret"),Secrets.hash("secret"));}
 @Test void independentClientQuota(){RateLimitService s=new RateLimitService(new Counters(),CLOCK);for(int i=0;i<5;i++)assertTrue(s.consume(CLIENT).allowed());assertFalse(s.consume(CLIENT).allowed());assertEquals(0,s.inspect(CLIENT).remaining());assertEquals(5,s.inspect(new Client("two","Two",5,60,true,"USER")).remaining());}
 @Test void concurrentQuotaAllowsOnlyLimit()throws Exception{RateLimitService s=new RateLimitService(new Counters(),CLOCK);ExecutorService pool=Executors.newFixedThreadPool(8);try{List<Callable<Boolean>> tasks=new ArrayList<>();for(int i=0;i<40;i++)tasks.add(()->s.consume(CLIENT).allowed());int allowed=0;for(Future<Boolean> f:pool.invokeAll(tasks))if(f.get())allowed++;assertEquals(5,allowed);assertEquals(40,s.inspect(CLIENT).used());}finally{pool.shutdownNow();}}
 @Test void jwtRejectsTamperingAndExpiry(){JwtService jwt=new JwtService("test-secret","",CLOCK);String token=jwt.issue("one",CLOCK.instant().plusSeconds(60));assertEquals("one",jwt.verify(token));String[] parts=token.split("\\.");String bad=parts[0]+"."+parts[1]+"."+(parts[2].startsWith("A")?"B":"A")+parts[2].substring(1);assertThrows(JwtException.class,()->jwt.verify(bad));String expired=jwt.issue("one",CLOCK.instant().minusSeconds(1));assertThrows(JwtException.class,()->jwt.verify(expired));}
 @Test void accountRegistrationAndLogin(){Clients repo=new Clients();JwtService jwt=new JwtService("test-secret","",CLOCK);AuthService auth=new AuthService(repo,new BCryptPasswordEncoder(4),jwt,CLOCK,"strong-admin");AuthRequest r=new AuthRequest("student",null,"password123");auth.register(r);assertNotEquals(r.password(),repo.passwords.values().iterator().next());var login=auth.login(r);assertEquals("USER",login.role());assertEquals("student",auth.authenticate(null,"Bearer "+login.token()).name());assertThrows(ResponseStatusException.class,()->auth.login(new AuthRequest("student",null,"badpassword")));assertThrows(ResponseStatusException.class,()->auth.requireAdmin("bad"));assertDoesNotThrow(()->auth.requireAdmin("strong-admin"));}
 @Test void unauthorizedFilterStopsChain()throws Exception{AuthService auth=new AuthService(new Clients(),new BCryptPasswordEncoder(4),new JwtService("test","",CLOCK),CLOCK,"admin");MockHttpServletRequest r=new MockHttpServletRequest("GET","/gateway/products");r.setServletPath("/gateway/products");MockHttpServletResponse response=new MockHttpServletResponse();new JwtAuthenticationFilter(auth).doFilter(r,response,(a,b)->fail("Unauthorized request passed filter"));assertEquals(401,response.getStatus());}
 @Test void rateLimitFilterReturns429AndHeaders()throws Exception{RateLimitService limiter=new RateLimitService(new Counters(),CLOCK);RateLimitingFilter filter=new RateLimitingFilter(limiter);for(int i=0;i<6;i++){MockHttpServletRequest r=new MockHttpServletRequest("GET","/gateway/products");r.setServletPath("/gateway/products");r.setAttribute(JwtAuthenticationFilter.CLIENT,CLIENT);MockHttpServletResponse s=new MockHttpServletResponse();filter.doFilter(r,s,(a,b)->{});assertEquals(i<5?200:429,s.getStatus());if(i==5){assertEquals("0",s.getHeader("X-RateLimit-Remaining"));assertEquals("60",s.getHeader("Retry-After"));}}}
 @Test void unknownRouteRejected(){GatewayRoutingService router=new GatewayRoutingService();assertEquals(404,assertThrows(ResponseStatusException.class,()->router.route("https://example.com","GET",null,8080)).getStatusCode().value());}
 @Test void monitoringRecordsDeniedRequest()throws Exception{List<ApiLog> recorded=new ArrayList<>();ApiLogRepository repo=new ApiLogRepository(null){@Override public void save(ApiLog l){recorded.add(l);}};ApiLoggingFilter filter=new ApiLoggingFilter(new ApiLogService(repo,CLOCK));MockHttpServletRequest r=new MockHttpServletRequest("GET","/gateway/products");r.setServletPath("/gateway/products");r.setAttribute(JwtAuthenticationFilter.CLIENT,CLIENT);MockHttpServletResponse s=new MockHttpServletResponse();filter.doFilter(r,s,(a,b)->s.setStatus(429));assertEquals(1,recorded.size());assertEquals(429,recorded.get(0).status());assertEquals("one",recorded.get(0).clientId());}
}
