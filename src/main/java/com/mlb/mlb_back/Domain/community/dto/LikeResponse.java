package com.mlb.mlb_back.Domain.community.dto;

/** 좋아요 토글 결과 (게시글/댓글 공용) */
public record LikeResponse(boolean liked, int likeCount) {
}