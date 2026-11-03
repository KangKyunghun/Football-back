package com.mlb.mlb_back.Domain.community.controller;

import com.mlb.mlb_back.Domain.community.dto.LikeResponse;
import com.mlb.mlb_back.Domain.community.dto.PostRequest;
import com.mlb.mlb_back.Domain.community.dto.PostResponse;
import com.mlb.mlb_back.Domain.community.dto.PostSearchCondition;
import com.mlb.mlb_back.Domain.community.dto.PostSearchType;
import com.mlb.mlb_back.Domain.community.service.PostService;
import com.mlb.mlb_back.Global.exception.ApiException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/posts")
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;

    // ──────────────────────────────────────────────
    // 게시글 CRUD
    // ──────────────────────────────────────────────

    /**
     * 게시글 작성
     * POST /api/posts
     */
    @PostMapping
    public ResponseEntity<PostResponse> create(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody PostRequest request) {
        return ResponseEntity.ok(postService.create(requireEmail(userDetails), request));
    }

    /**
     * 게시글 목록 (페이징 + 검색/필터 통합)
     * GET /api/posts?category=FREE&keyword=야구&searchType=TITLE_CONTENT&playerId=&teamId=&page=0&size=20&sort=createdAt,desc
     */
    @GetMapping
    public ResponseEntity<Page<PostResponse>> getList(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false, defaultValue = "TITLE_CONTENT") PostSearchType searchType,
            @RequestParam(required = false) Long playerId,
            @RequestParam(required = false) Long teamId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        PostSearchCondition cond = new PostSearchCondition(category, keyword, searchType, playerId, teamId, null);
        return ResponseEntity.ok(postService.search(emailOrNull(userDetails), cond, pageable));
    }

    /**
     * 내가 쓴 글 (페이징)
     * GET /api/posts/my?page=0&size=20
     */
    @GetMapping("/my")
    public ResponseEntity<Page<PostResponse>> getMyPosts(
            @AuthenticationPrincipal UserDetails userDetails,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(postService.getMyPosts(requireEmail(userDetails), pageable));
    }

    /**
     * 게시글 상세 (조회수 증가)
     * GET /api/posts/{postId}
     */
    @GetMapping("/{postId}")
    public ResponseEntity<PostResponse> getDetail(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long postId) {
        return ResponseEntity.ok(postService.getDetail(emailOrNull(userDetails), postId));
    }

    /**
     * 수정용 단순 조회 (조회수 증가 없음) — 수정 페이지 진입 전용
     * GET /api/posts/{postId}/for-edit
     */
    @GetMapping("/{postId}/for-edit")
    public ResponseEntity<PostResponse> getForEdit(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long postId) {
        return ResponseEntity.ok(postService.getForEdit(requireEmail(userDetails), postId));
    }

    /**
     * 게시글 수정
     * PUT /api/posts/{postId}
     * PIN이 설정된 글: X-Delete-Pin 헤더 필요
     */
    @PutMapping("/{postId}")
    public ResponseEntity<PostResponse> update(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long postId,
            @RequestHeader(value = "X-Delete-Pin", required = false) String deletePin,
            @Valid @RequestBody PostRequest request) {
        return ResponseEntity.ok(postService.update(requireEmail(userDetails), postId, deletePin, request));
    }

    /**
     * 게시글 삭제
     * DELETE /api/posts/{postId}
     * PIN이 설정된 글: X-Delete-Pin 헤더에 4자리 PIN 필요
     * PIN 없는 글: 헤더 없이 삭제 가능
     */
    @DeleteMapping("/{postId}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long postId,
            @RequestHeader(value = "X-Delete-Pin", required = false) String deletePin) {
        postService.delete(requireEmail(userDetails), postId, deletePin);
        return ResponseEntity.noContent().build();
    }

    // ──────────────────────────────────────────────
    // 좋아요
    // ──────────────────────────────────────────────

    /**
     * 게시글 좋아요 토글
     * POST /api/posts/{postId}/like  →  { "liked": true, "likeCount": 12 }
     */
    @PostMapping("/{postId}/like")
    public ResponseEntity<LikeResponse> toggleLike(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long postId) {
        return ResponseEntity.ok(postService.toggleLike(requireEmail(userDetails), postId));
    }

    // ──────────────────────────────────────────────
    // 내부 헬퍼
    // ──────────────────────────────────────────────

    private String emailOrNull(UserDetails userDetails) {
        return userDetails != null ? userDetails.getUsername() : null;
    }

    private String requireEmail(UserDetails userDetails) {
        if (userDetails == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다");
        }
        return userDetails.getUsername();
    }
}