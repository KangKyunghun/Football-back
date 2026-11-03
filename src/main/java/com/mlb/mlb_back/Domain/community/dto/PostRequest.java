package com.mlb.mlb_back.Domain.community.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class PostRequest {

    @NotBlank(message = "제목을 입력해주세요")
    @Size(max = 200, message = "제목은 200자 이하여야 합니다")
    private String title;

    @NotBlank(message = "내용을 입력해주세요")
    @Size(max = 10000, message = "내용은 10000자 이하여야 합니다")
    private String content;

    // FREE, ANALYSIS, PLAYER, TEAM (대소문자 무시). 생략하면 작성 시 FREE, 수정 시 기존 값 유지
    @Pattern(regexp = "(?i)FREE|ANALYSIS|PLAYER|TEAM", message = "카테고리는 FREE, ANALYSIS, PLAYER, TEAM 중 하나여야 합니다")
    private String category;

    private Long relatedPlayerId;
    private Long relatedTeamId;

    /** 작성 시 설정하는 삭제용 PIN (4자리 숫자, 선택) */
    @Pattern(regexp = "^\\d{4}$", message = "PIN은 숫자 4자리여야 합니다")
    private String deletePin;
}