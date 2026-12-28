package com.example.gateway.service;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
@Service
public class GatewayRoutingService {
 public static final Map<String,Set<String>> ROUTES=Map.of("catalog",Set.of("GET"),"products",Set.of("GET"),"orders",Set.of("GET"),"users",Set.of("GET"),"echo",Set.of("GET","POST"));
 private final String internalToken=UUID.randomUUID().toString();
 private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).followRedirects(HttpClient.Redirect.NEVER).build();
 public boolean validInternal(String token){return com.example.gateway.security.Secrets.equal(internalToken,token);}
 public ResponseEntity<byte[]> route(String route,String method,byte[] body,int localPort){
  if(!ROUTES.getOrDefault(route,Set.of()).contains(method))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Unknown gateway route");
  if(body!=null&&body.length>65536)throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,"Maximum payload is 64 KB");
  try{
   HttpRequest.Builder out=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+localPort+"/internal/demo/"+route)).timeout(Duration.ofSeconds(5)).header("X-Internal-Token",internalToken);
   if(body!=null)out.header("Content-Type","application/json");
   HttpResponse<byte[]> result=http.send(out.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofByteArray(body)).build(),HttpResponse.BodyHandlers.ofByteArray());
   return ResponseEntity.status(result.statusCode()).contentType(MediaType.APPLICATION_JSON).header("X-Gateway-Route",route).body(result.body());
  }catch(InterruptedException ex){Thread.currentThread().interrupt();throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Proxy interrupted");}catch(Exception e){throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Upstream unavailable");}
 }
}
