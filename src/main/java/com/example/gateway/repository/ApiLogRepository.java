package com.example.gateway.repository;
import com.example.gateway.entity.ApiLog;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import java.time.Duration;
import java.util.*;
@Repository
public class ApiLogRepository {
 static final String COLLECTION="gateway_api_logs";
 private final MongoTemplate mongo;
 public ApiLogRepository(MongoTemplate mongo){this.mongo=mongo;}
 public void initialize(){
  mongo.indexOps(COLLECTION).ensureIndex(new Index().on("timestamp",Sort.Direction.ASC).expire(Duration.ofDays(30)));
  mongo.indexOps(COLLECTION).ensureIndex(new Index().on("clientId",Sort.Direction.ASC).on("timestamp",Sort.Direction.DESC));
 }
 public void save(ApiLog l){mongo.insert(new Document("_id",l.id()).append("clientId",l.clientId()).append("path",l.path()).append("method",l.method()).append("status",l.status()).append("durationMs",l.durationMs()).append("timestamp",Date.from(l.timestamp())),COLLECTION);}
 private Query query(String client,Integer status){
  Query q=new Query();if(client!=null)q.addCriteria(Criteria.where("clientId").is(client));if(status!=null)q.addCriteria(Criteria.where("status").is(status));return q;
 }
 public List<ApiLog> list(String client,Integer status,int page,int size){
  return mongo.find(query(client,status).with(Sort.by(Sort.Direction.DESC,"timestamp")).skip((long)page*size).limit(size),Document.class,COLLECTION)
   .stream().map(d->new ApiLog(d.getString("_id"),d.getString("clientId"),d.getString("path"),d.getString("method"),d.getInteger("status"),((Number)d.get("durationMs")).longValue(),d.getDate("timestamp").toInstant())).toList();
 }
 public long count(String client,Integer status){return mongo.count(query(client,status),COLLECTION);}
 public long successes(String client){return mongo.count(query(client,null).addCriteria(Criteria.where("status").gte(200).lt(300)),COLLECTION);}
}
