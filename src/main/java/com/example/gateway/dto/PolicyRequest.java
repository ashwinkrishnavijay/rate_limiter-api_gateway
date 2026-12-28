package com.example.gateway.dto;
import jakarta.validation.constraints.*;
public record PolicyRequest(@NotNull @Min(1) @Max(1000) Integer limit,@NotNull @Min(1) @Max(3600) Integer windowSeconds) {}
