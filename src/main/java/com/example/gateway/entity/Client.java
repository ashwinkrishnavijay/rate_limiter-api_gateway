package com.example.gateway.entity;
public record Client(String id,String name,int limit,int windowSeconds,boolean active,String role) {}
