package com.example.gateway.repository;
import com.example.gateway.entity.Client;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.stereotype.Repository;
import java.time.Instant;
import java.util.*;
@Repository
public class ClientRepository {
 public static final String KEYS="gateway_keys",ACCOUNTS="gateway_accounts";
 private final MongoTemplate mongo;
 public ClientRepository(MongoTemplate mongo){this.mongo=mongo;}
 public Optional<Client> find(String id){return Optional.ofNullable(mongo.findById(id,Document.class,KEYS)).map(ClientRepository::map);}
 public void ensure(String id,String name,int limit,int window,String role){
  mongo.upsert(Query.query(Criteria.where("_id").is(id)),new Update().setOnInsert("name",name).setOnInsert("limit",limit).setOnInsert("windowSeconds",window).setOnInsert("role",role).setOnInsert("active",true).setOnInsert("createdAt",Date.from(Instant.now())),KEYS);
 }
 public void insert(String id,String name,int limit,int window,String role){mongo.insert(new Document("_id",id).append("name",name).append("limit",limit).append("windowSeconds",window).append("role",role).append("active",true).append("createdAt",Date.from(Instant.now())),KEYS);}
 public void insertAccount(String id,String name,String passwordHash){mongo.insert(new Document("_id",id).append("name",name).append("passwordHash",passwordHash).append("createdAt",Date.from(Instant.now())),ACCOUNTS);}
 public Optional<String> passwordHash(String id){return Optional.ofNullable(mongo.findById(id,Document.class,ACCOUNTS)).map(x->x.getString("passwordHash"));}
 public List<Client> list(){return mongo.find(new Query().limit(200),Document.class,KEYS).stream().map(ClientRepository::map).toList();}
 public boolean revoke(String id){return mongo.updateFirst(Query.query(Criteria.where("_id").is(id)),new Update().set("active",false),KEYS).getMatchedCount()>0;}
 public boolean updatePolicy(String id,int limit,int window){return mongo.updateFirst(Query.query(Criteria.where("_id").is(id)),new Update().set("limit",limit).set("windowSeconds",window),KEYS).getMatchedCount()>0;}
 private static Client map(Document d){return new Client(d.getString("_id"),d.getString("name"),d.getInteger("limit",5),d.getInteger("windowSeconds",60),Boolean.TRUE.equals(d.getBoolean("active")),d.getString("role")==null?"USER":d.getString("role"));}
}
