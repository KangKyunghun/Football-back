package com.mlb.mlb_back.Domain.community.dto;

import com.mlb.mlb_back.Domain.community.entity.Post;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class PostResponse {

    private Long id;
    private Long userId;
    private String nickname;
    private String title;
    private String content;         // 목록(summary)에서는 null
    private String category;
    private Long relatedPlayerId;
    private Long relatedTeamId;
    private Integer likeCount;
    private Integer viewCount;
    private int commentCount;       // 삭제되지 않은 댓글 + 대댓글 수
    private boolean liked;          // 현재 유저의 좋아요 여부
    private boolean hasPinSet;      // 삭제 PIN 설정 여부 (PIN 값 자체는 노출 안 함)
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static PostResponse from(Post post, boolean liked, int commentCount) {
        return base(post, liked, commentCount)
                .content(post.getContent())
                .build();
    }

    // 목록 조회용 (content 제외 버전)
    public static PostResponse summary(Post post, boolean liked, int commentCount) {
        return base(post, liked, commentCount).build();
    }

    private static PostResponseBuilder base(Post post, boolean liked, int commentCount) {
        return PostResponse.builder()
                .id(post.getId())
                .userId(post.getUser().getId())
                .nickname(post.getUser().getNickname())
                .title(post.getTitle())
                .category(post.getCategory())
                .relatedPlayerId(post.getRelatedPlayerId())
                .relatedTeamId(post.getRelatedTeamId())
                .likeCount(post.getLikeCount())
                .viewCount(post.getViewCount())
                .commentCount(commentCount)
                .liked(liked)
                .hasPinSet(post.getDeletePin() != null)  // ← 추가
                .createdAt(post.getCreatedAt())
                .updatedAt(post.getUpdatedAt());
    }
}