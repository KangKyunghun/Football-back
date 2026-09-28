package com.mlb.mlb_back.Domain.user.dto;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class UpdateProfileRequest {

    @Size(min = 2, max = 50, message = "닉네임은 2~50자여야 합니다")
    private String nickname;       // null이면 변경 안 함

    private String currentPassword; // 비밀번호 변경 시 현재 비밀번호 확인용

    @Size(min = 10, max = 100, message = "비밀번호는 10~100자여야 합니다")
    private String newPassword;     // null이면 변경 안 함
}