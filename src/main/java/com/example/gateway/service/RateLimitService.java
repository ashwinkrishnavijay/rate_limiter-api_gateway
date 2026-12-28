package com.example.gateway.service;
import com.example.gateway.entity.*;
import com.example.gateway.repository.QuotaRepository;
import org.springframework.stereotype.Service;
import java.time.Clock;
@Service
public class RateLimitService {
 private final QuotaRepository repository;
 private final Clock clock;
 public RateLimitService(QuotaRepository repository,Clock clock){this.repository=repository;this.clock=clock;}
 public static long windowStart(long epoch,int seconds){return Math.floorDiv(epoch,seconds)*seconds;}
 private Quota quota(Client c,boolean consume){long start=windowStart(clock.instant().getEpochSecond(),c.windowSeconds());long used=consume?repository.increment(c.id(),start,c.windowSeconds()):repository.read(c.id(),start,c.windowSeconds());return new Quota(c.limit(),used,start+c.windowSeconds(),c.windowSeconds());}
 public Quota consume(Client c){return quota(c,true);}
 public Quota inspect(Client c){return quota(c,false);}
 public long retryAfter(Quota q){return Math.max(1,q.resetEpochSeconds()-clock.instant().getEpochSecond());}
}
