package com.example.gateway.entity;
public record Quota(int limit,long used,long resetEpochSeconds,int windowSeconds) {
 public long remaining(){return Math.max(0,limit-used);}
 public boolean allowed(){return used<=limit;}
}
