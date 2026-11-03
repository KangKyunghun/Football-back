package com.mlb.mlb_back.Domain.community.dto;

/**
 * 게시글 목록 검색/필터 조건. null 인 항목은 조건에서 제외됩니다.
 */
public record PostSearchCondition(
        String category,
        String keyword,
        PostSearchType searchType,
        Long playerId,
        Long teamId,
        Long authorId
) {
}