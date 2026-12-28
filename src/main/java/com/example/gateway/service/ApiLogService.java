package com.example.gateway.service;
import com.example.gateway.entity.ApiLog;
import com.example.gateway.repository.ApiLogRepository;
import org.springframework.stereotype.Service;
import java.time.Clock;
import java.util.*;
@Service
public class ApiLogService {
 private final ApiLogRepository log;private final Clock clock;
 public ApiLogService(ApiLogRepository log,Clock clock){this.log=log;this.clock=clock;}
 public void record(String client,String path,String method,int status,long durationMs){log.save(new ApiLog(UUID.randomUUID().toString(),client,path,method,status,durationMs,clock.instant()));}
 public Map<String,Object> list(String client,Integer status,int page,int size){return Map.of("content",log.list(client,status,page,size),"page",page,"size",size,"totalElements",log.count(client,status));}
 public Map<String,Long> stats(String client){return Map.of("totalRequests",log.count(client,null),"successfulRequests",log.successes(client),"unauthorizedRequests",log.count(client,401),"rateLimitedRequests",log.count(client,429));}
}
