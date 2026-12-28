package com.example.gateway.dto;
public record AuthResponse(String token,String tokenType,String expiresAt,int limit,String role) {}
