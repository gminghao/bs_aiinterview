package com.muyulu.aijavainterviewer.model.dto;


import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UserDto(
        @NotBlank String username,
        @NotBlank String userAccount,
        @NotBlank @Size(min = 8, max = 64, message = "密码需为 8-64 位") String password
) {}

