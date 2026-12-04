package com.smartlogistics.network.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateLocationRequest(
        @NotBlank @Size(max = 50) String code,
        @NotBlank @Size(max = 150) String name
) {
}