package com.example.gateway.repository;
import org.bson.Document;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.*;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import java.time.*;
import java.util.Date;
@Repository
public class QuotaRepository {
 private static final String COLLECTION="gateway_counters";
 private final MongoTemplate mongo;
 public QuotaRepository(MongoTemplate mongo){this.mongo=mongo;}
 public void initialize(){mongo.indexOps(COLLECTION).ensureIndex(new Index().on("expiresAt",Sort.Direction.ASC).expire(Duration.ZERO));}
 private String key(String client,long start,int length){return client+":"+length+":"+start;}
 public long increment(String client,long start,int length){
  Query q=Query.query(Criteria.where("_id").is(key(client,start,length)));
  Update u=new Update().inc("count",1L).setOnInsert("clientId",client).setOnInsert("windowStart",start).setOnInsert("expiresAt",Date.from(Instant.ofEpochSecond(start+length+120)));
  Document d;
  try{d=mongo.findAndModify(q,u,FindAndModifyOptions.options().upsert(true).returnNew(true),Document.class,COLLECTION);}
  catch(DuplicateKeyException ex){d=mongo.findAndModify(q,u,FindAndModifyOptions.options().returnNew(true),Document.class,COLLECTION);}
  if(d==null)throw new IllegalStateException("Quota counter unavailable");
  return ((Number)d.get("count")).longValue();
 }
 public long read(String client,long start,int length){Document d=mongo.findById(key(client,start,length),Document.class,COLLECTION);return d==null?0:((Number)d.get("count")).longValue();}
}
