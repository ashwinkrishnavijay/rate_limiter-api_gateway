package com.example.gateway;
import com.example.gateway.entity.*;
import com.example.gateway.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,classes={ApiGatewayApplication.class,GatewayIntegrationTest.TestPersistence.class},properties={"GATEWAY_ADMIN_KEY=integration-admin-secret","GATEWAY_JWT_SECRET=integration-jwt-secret","spring.data.mongodb.uri=mongodb://127.0.0.1:27019/gateway_test?serverSelectionTimeoutMS=100","logging.level.org.mongodb.driver=OFF"})
class GatewayIntegrationTest {
 @TestConfiguration
 static class TestPersistence {
  @Bean @Primary Clock fixedClock(){return GatewayControllerTest.CLOCK;}
  @Bean @Primary ClientRepository clients(){return new GatewayControllerTest.Clients();}
  @Bean @Primary QuotaRepository quotas(){return new GatewayControllerTest.Counters(){@Override public void initialize(){}};}
  @Bean @Primary ApiLogRepository audit(){return new ApiLogRepository(null){
   final List<ApiLog> records=new CopyOnWriteArrayList<>();
   @Override public void initialize(){}
   @Override public void save(ApiLog l){records.add(l);}
   List<ApiLog> selected(String client,Integer status){return records.stream().filter(l->client==null||client.equals(l.clientId())).filter(l->status==null||status==l.status()).toList();}
   @Override public List<ApiLog> list(String c,Integer s,int page,int size){return selected(c,s).stream().skip((long)page*size).limit(size).toList();}
   @Override public long count(String c,Integer s){return selected(c,s).size();}
   @Override public long successes(String c){return selected(c,null).stream().filter(x->x.status()>=200&&x.status()<300).count();}
  };}
 }
 @Autowired TestRestTemplate http;
 @Test void authRoutingQuotaAndMonitoringAcrossRealHttp(){
  var reg=http.postForEntity("/auth/register",Map.of("username","integration-user","password","test-password-123"),Map.class);assertEquals(201,reg.getStatusCode().value());
  var login=http.postForEntity("/auth/login",Map.of("username","integration-user","password","test-password-123"),Map.class);assertEquals(200,login.getStatusCode().value());
  String jwt=(String)login.getBody().get("token");assertNotNull(jwt);
  assertEquals(401,http.getForEntity("/gateway/products",String.class).getStatusCode().value());
  HttpHeaders h=new HttpHeaders();h.setBearerAuth(jwt);
  for(String path:List.of("products","orders","users","catalog","echo")){var result=http.exchange("/gateway/"+path,HttpMethod.GET,new HttpEntity<>(h),String.class);assertEquals(200,result.getStatusCode().value(),path+" "+result.getBody());assertEquals(path,result.getHeaders().getFirst("X-Gateway-Route"));}
  var blocked=http.exchange("/gateway/catalog",HttpMethod.GET,new HttpEntity<>(h),String.class);assertEquals(429,blocked.getStatusCode().value());assertEquals("0",blocked.getHeaders().getFirst("X-RateLimit-Remaining"));
  var stats=http.exchange("/monitor/stats",HttpMethod.GET,new HttpEntity<>(h),Map.class);assertEquals(200,stats.getStatusCode().value());assertEquals(6,((Number)stats.getBody().get("totalRequests")).intValue());assertEquals(1,((Number)stats.getBody().get("rateLimitedRequests")).intValue());
  var violations=http.exchange("/monitor/logs/violations",HttpMethod.GET,new HttpEntity<>(h),Map.class);assertEquals(200,violations.getStatusCode().value());assertEquals(1,((Number)violations.getBody().get("totalElements")).intValue());
  assertEquals(403,http.getForEntity("/internal/demo/products",String.class).getStatusCode().value());
  assertEquals(403,http.getForEntity("/api/admin/keys",String.class).getStatusCode().value());
  HttpHeaders admin=new HttpHeaders();admin.set("X-Admin-Key","integration-admin-secret");var all=http.exchange("/monitor/stats",HttpMethod.GET,new HttpEntity<>(admin),Map.class);assertEquals(200,all.getStatusCode().value());assertEquals(1,((Number)all.getBody().get("unauthorizedRequests")).intValue());
 }
}
