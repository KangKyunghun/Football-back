package com.mlb.mlb_back.Domain.user.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;

@Getter
public class DeleteAccountRequest {

    @NotBlank(message = "비밀번호는 필수입니다")
    private String password;
}