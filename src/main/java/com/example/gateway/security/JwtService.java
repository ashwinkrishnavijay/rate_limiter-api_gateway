package com.example.gateway.security;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.time.*;
import java.util.Date;
import javax.crypto.SecretKey;
import java.security.SecureRandom;
@Service
public class JwtService {
 private final SecretKey key;private final Clock clock;
 public JwtService(@Value("${GATEWAY_JWT_SECRET:}") String jwt,@Value("${GATEWAY_ADMIN_KEY:}") String admin,Clock clock){
  this.clock=clock;
  byte[] bytes;if(!jwt.isBlank())bytes=Secrets.digest("jwt:"+jwt);else if(!admin.isBlank())bytes=Secrets.digest("jwt-derived:"+admin);else{bytes=new byte[32];new SecureRandom().nextBytes(bytes);}
  key=Keys.hmacShaKeyFor(bytes);
 }
 public String issue(String subject,Instant expires){return Jwts.builder().issuer("rate-gateway").subject(subject).issuedAt(Date.from(clock.instant())).expiration(Date.from(expires)).signWith(key).compact();}
 public String verify(String token){return Jwts.parser().verifyWith(key).requireIssuer("rate-gateway").clock(()->Date.from(clock.instant())).build().parseSignedClaims(token).getPayload().getSubject();}
}
