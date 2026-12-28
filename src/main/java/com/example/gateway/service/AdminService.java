package com.example.gateway.service;
import com.example.gateway.dto.*;
import com.example.gateway.entity.Client;
import com.example.gateway.repository.ClientRepository;
import com.example.gateway.security.Secrets;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
@Service
public class AdminService{
 private final ClientRepository repo;
 public AdminService(ClientRepository repo){this.repo=repo;}
 public Map<String,Object> create(KeyRequest r){String token="gw_"+UUID.randomUUID()+UUID.randomUUID();String id=Secrets.hash(token);int seconds=r.windowSeconds()==null?60:r.windowSeconds();repo.insert(id,r.name().trim(),r.limit(),seconds,"USER");return Map.of("id",id,"apiKey",token,"limit",r.limit(),"windowSeconds",seconds);}
 public List<Client> list(){return repo.list();}
 public void revoke(String id){protectDemo(id);if(!repo.revoke(id))throw notFound();}
 public Client policy(String id,PolicyRequest p){protectDemo(id);if(!repo.updatePolicy(id,p.limit(),p.windowSeconds()))throw notFound();return repo.find(id).orElseThrow(AdminService::notFound);}
 private void protectDemo(String id){if(id.equals(Secrets.hash(AuthService.DEMO_KEY)))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"The public evaluation key cannot be modified");}
 private static ResponseStatusException notFound(){return new ResponseStatusException(HttpStatus.NOT_FOUND,"Client not found");}
}
