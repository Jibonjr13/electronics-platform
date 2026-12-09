package com.electronics.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
public class CollectVoucherRequest {

    @NotBlank(message = "Coupon code is required")
    @Size(max = 60, message = "Coupon code cannot exceed 60 characters")
    private String code;
}