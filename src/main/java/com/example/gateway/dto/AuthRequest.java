package com.example.gateway.dto;
import jakarta.validation.constraints.NotBlank;
public record AuthRequest(String username,String email,@NotBlank String password) {}
