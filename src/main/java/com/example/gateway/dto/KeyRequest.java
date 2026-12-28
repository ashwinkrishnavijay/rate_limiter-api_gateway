package com.example.gateway.dto;
import jakarta.validation.constraints.*;
public record KeyRequest(@NotBlank @Size(max=80) String name,@NotNull @Min(1) @Max(1000) Integer limit,@Min(1) @Max(3600) Integer windowSeconds) {}
