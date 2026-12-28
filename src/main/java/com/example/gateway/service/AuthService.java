package com.example.gateway.service;
import com.example.gateway.dto.*;
import com.example.gateway.entity.Client;
import com.example.gateway.repository.ClientRepository;
import com.example.gateway.security.*;
import io.jsonwebtoken.JwtException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
@Service
public class AuthService {
 public static final String DEMO_KEY="gateway-demo-key";
 private final ClientRepository repo;private final BCryptPasswordEncoder encoder;private final JwtService jwt;private final Clock clock;private final String admin;
 public AuthService(ClientRepository repo,BCryptPasswordEncoder encoder,JwtService jwt,Clock clock,@Value("${GATEWAY_ADMIN_KEY:}")String admin){this.repo=repo;this.encoder=encoder;this.jwt=jwt;this.clock=clock;this.admin=admin;}
 public void initialize(){repo.ensure(Secrets.hash(DEMO_KEY),"Evaluation demo",5,60,"USER");}
 private String identity(AuthRequest req){String id=req.username()!=null&&!req.username().isBlank()?req.username():req.email();if(id==null||id.isBlank()||id.length()>120)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Username or email required (maximum 120 characters)");return id.trim().toLowerCase(Locale.ROOT);}
 private boolean validPassword(String p){return p!=null&&p.length()>=8&&p.getBytes(StandardCharsets.UTF_8).length<=72;}
 public Map<String,Object> register(AuthRequest req){
  String name=identity(req);if(!validPassword(req.password()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Password requires 8–72 UTF-8 bytes");
  String id="account_"+Secrets.hash(name);try{repo.insertAccount(id,name,encoder.encode(req.password()));}catch(DuplicateKeyException e){throw new ResponseStatusException(HttpStatus.CONFLICT,"Account already exists");}
  repo.ensure(id,name,5,60,"USER");return Map.of("message","Registered","username",name,"limit",5,"role","USER");
 }
 public AuthResponse login(AuthRequest req){
  String id="account_"+Secrets.hash(identity(req));String hash=repo.passwordHash(id).orElse(null);
  if(hash==null||!validPassword(req.password())||!encoder.matches(req.password(),hash))throw unauthorized();
  Client c=repo.find(id).filter(Client::active).orElseThrow(AuthService::unauthorized);
  Instant expiration=clock.instant().plus(Duration.ofHours(1));return new AuthResponse(jwt.issue(id,expiration),"Bearer",expiration.toString(),c.limit(),c.role());
 }
 public Client authenticate(String key,String bearer){
  if(key!=null&&!key.isBlank()&&key.length()<=200){Optional<Client> c=repo.find(Secrets.hash(key)).filter(Client::active);if(c.isPresent())return c.get();if(bearer==null&&key.startsWith("ey"))bearer="Bearer "+key;}
  if(bearer!=null&&bearer.startsWith("Bearer ")&&bearer.length()<=4096){try{return repo.find(jwt.verify(bearer.substring(7))).filter(Client::active).orElseThrow(AuthService::unauthorized);}catch(JwtException|IllegalArgumentException e){throw unauthorized();}}
  throw unauthorized();
 }
 public boolean isAdmin(String supplied){return !admin.isBlank()&&Secrets.equal(admin,supplied);}
 public void requireAdmin(String supplied){if(!isAdmin(supplied))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Valid X-Admin-Key required");}
 public static ResponseStatusException unauthorized(){return new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid, expired or revoked credentials");}
}
