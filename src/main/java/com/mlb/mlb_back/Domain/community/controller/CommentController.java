package com.mlb.mlb_back.Domain.community.controller;

import com.mlb.mlb_back.Domain.community.dto.CommentRequest;
import com.mlb.mlb_back.Domain.community.dto.CommentResponse;
import com.mlb.mlb_back.Domain.community.dto.LikeResponse;
import com.mlb.mlb_back.Domain.community.service.CommentService;
import com.mlb.mlb_back.Global.exception.ApiException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/comments")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

    // ──────────────────────────────────────────────
    // 댓글 CRUD
    // ──────────────────────────────────────────────

    /**
     * 댓글 작성 (parentId 없으면 댓글, 있으면 대댓글)
     * POST /api/comments/{postId}
     * Body: { "content": "...", "parentId": null }
     */
    @PostMapping("/{postId}")
    public ResponseEntity<CommentResponse> create(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long postId,
            @Valid @RequestBody CommentRequest request) {
        return ResponseEntity.ok(commentService.create(requireEmail(userDetails), postId, request));
    }

    /**
     * 게시글 댓글 목록 (트리 구조: 댓글 + 대댓글)
     * GET /api/comments/{postId}
     */
    @GetMapping("/{postId}")
    public ResponseEntity<List<CommentResponse>> getComments(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long postId) {
        String email = userDetails != null ? userDetails.getUsername() : null;
        return ResponseEntity.ok(commentService.getComments(email, postId));
    }

    /**
     * 내가 쓴 댓글
     * GET /api/comments/my
     */
    @GetMapping("/my")
    public ResponseEntity<List<CommentResponse>> getMyComments(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(commentService.getMyComments(requireEmail(userDetails)));
    }

    /**
     * 댓글 수정
     * PUT /api/comments/{commentId}
     */
    @PutMapping("/{commentId}")
    public ResponseEntity<CommentResponse> update(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long commentId,
            @Valid @RequestBody CommentRequest request) {
        return ResponseEntity.ok(commentService.update(requireEmail(userDetails), commentId, request));
    }

    /**
     * 댓글 삭제 (대댓글이 있으면 "삭제된 댓글입니다"로 남기고, 없으면 완전 삭제)
     * DELETE /api/comments/{commentId}
     */
    @DeleteMapping("/{commentId}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long commentId) {
        commentService.delete(requireEmail(userDetails), commentId);
        return ResponseEntity.noContent().build();
    }

    // ──────────────────────────────────────────────
    // 좋아요
    // ──────────────────────────────────────────────

    /**
     * 댓글 좋아요 토글
     * POST /api/comments/{commentId}/like  →  { "liked": true, "likeCount": 3 }
     */
    @PostMapping("/{commentId}/like")
    public ResponseEntity<LikeResponse> toggleLike(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long commentId) {
        return ResponseEntity.ok(commentService.toggleLike(requireEmail(userDetails), commentId));
    }

    /** 로그인이 필요한 API 에서 비로그인이면 NPE(500) 대신 401 */
    private String requireEmail(UserDetails userDetails) {
        if (userDetails == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다");
        }
        return userDetails.getUsername();
    }
}