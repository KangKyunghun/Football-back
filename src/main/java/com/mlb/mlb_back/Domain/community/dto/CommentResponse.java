package com.mlb.mlb_back.Domain.community.dto;

import com.mlb.mlb_back.Domain.community.entity.Comment;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Builder
public class CommentResponse {

    public static final String DELETED_CONTENT = "삭제된 댓글입니다.";

    private Long id;
    private Long postId;
    private Long userId;            // 삭제된 댓글이면 null
    private String nickname;        // 삭제된 댓글이면 null
    private Long parentId;          // null이면 최상위 댓글
    private String content;
    private Integer likeCount;
    private boolean liked;          // 현재 유저의 좋아요 여부
    private boolean deleted;        // true면 "삭제된 댓글입니다" 자리표시 (대댓글 보존용)
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Setter
    private List<CommentResponse> replies;  // 대댓글 (최상위 댓글일 때만)

    public static CommentResponse from(Comment comment, boolean liked) {
        boolean deleted = comment.isDeleted();
        return CommentResponse.builder()
                .id(comment.getId())
                .postId(comment.getPost().getId())
                .userId(deleted ? null : comment.getUser().getId())
                .nickname(deleted ? null : comment.getUser().getNickname())
                .parentId(comment.getParent() != null ? comment.getParent().getId() : null)
                .content(deleted ? DELETED_CONTENT : comment.getContent())
                .likeCount(deleted ? 0 : comment.getLikeCount())
                .liked(!deleted && liked)
                .deleted(deleted)
                .createdAt(comment.getCreatedAt())
                .updatedAt(comment.getUpdatedAt())
                .build();
    }
}