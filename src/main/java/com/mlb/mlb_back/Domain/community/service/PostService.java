package com.mlb.mlb_back.Domain.community.service;

import com.mlb.mlb_back.Domain.community.dto.LikeResponse;
import com.mlb.mlb_back.Domain.community.dto.PostRequest;
import com.mlb.mlb_back.Domain.community.dto.PostResponse;
import com.mlb.mlb_back.Domain.community.dto.PostSearchCondition;
import com.mlb.mlb_back.Domain.community.entity.Post;
import com.mlb.mlb_back.Domain.community.entity.PostLike;
import com.mlb.mlb_back.Domain.community.repository.CommentLikeRepository;
import com.mlb.mlb_back.Domain.community.repository.CommentRepository;
import com.mlb.mlb_back.Domain.community.repository.PostLikeRepository;
import com.mlb.mlb_back.Domain.community.repository.PostRepository;
import com.mlb.mlb_back.Domain.community.repository.PostSpecifications;
import com.mlb.mlb_back.Domain.user.entity.User;
import com.mlb.mlb_back.Domain.user.repository.UserRepository;
import com.mlb.mlb_back.Global.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostService {

    // 정렬 허용 필드 화이트리스트 (임의 필드로 정렬 요청이 오면 500 이 나므로 차단)
    private static final Set<String> ALLOWED_SORTS = Set.of("createdAt", "likeCount", "viewCount");
    private static final Set<String> CATEGORIES = Set.of("FREE", "ANALYSIS", "PLAYER", "TEAM");
    private static final int MAX_PAGE_SIZE = 50;

    private final PostRepository postRepository;
    private final PostLikeRepository postLikeRepository;
    private final CommentRepository commentRepository;
    private final CommentLikeRepository commentLikeRepository;
    private final UserRepository userRepository;

    // ──────────────────────────────────────────────
    // 게시글 CRUD
    // ──────────────────────────────────────────────

    /** 게시글 작성 */
    @Transactional
    public PostResponse create(String email, PostRequest request) {
        User user = getUser(email);

        Post post = Post.builder()
                .user(user)
                .title(request.getTitle())
                .content(request.getContent())
                .category(normalizeCategory(request.getCategory(), "FREE"))
                .relatedPlayerId(request.getRelatedPlayerId())
                .relatedTeamId(request.getRelatedTeamId())
                .deletePin(request.getDeletePin())  // ← 추가
                .likeCount(0)
                .viewCount(0)
                .build();

        return PostResponse.from(postRepository.save(post), false, 0);
    }

    /**
     * 게시글 목록 (페이징 + 검색/필터 통합)
     * 카테고리 / 키워드(제목, 제목+내용, 작성자) / 선수 / 팀 조건을 동시에 적용할 수 있습니다.
     */
    public Page<PostResponse> search(String email, PostSearchCondition cond, Pageable pageable) {
        Long userId = findUserId(email);

        Page<Post> page = postRepository.findAll(PostSpecifications.from(cond), sanitize(pageable));

        List<Long> ids = page.getContent().stream().map(Post::getId).toList();
        Set<Long> likedIds = likedPostIds(userId, ids);
        Map<Long, Long> commentCounts = commentCounts(ids);

        return page.map(post -> PostResponse.summary(
                post,
                likedIds.contains(post.getId()),
                commentCounts.getOrDefault(post.getId(), 0L).intValue()));
    }

    /** 내가 쓴 글 (페이징) */
    public Page<PostResponse> getMyPosts(String email, Pageable pageable) {
        User user = getUser(email);
        PostSearchCondition cond = new PostSearchCondition(null, null, null, null, null, user.getId());
        return search(email, cond, pageable);
    }

    /** 게시글 상세 조회 (조회수 증가) */
    @Transactional
    public PostResponse getDetail(String email, Long postId) {
        // 조회수는 atomic update 로 올리고, 이후 최신 값을 다시 읽는다
        postRepository.increaseViewCount(postId);
        Post post = getPostWithUser(postId);

        Long userId = findUserId(email);
        boolean liked = userId != null && postLikeRepository.existsByPost_IdAndUser_Id(postId, userId);
        int commentCount = (int) commentRepository.countByPost_IdAndDeletedFalse(postId);

        return PostResponse.from(post, liked, commentCount);
    }

    /**
     * 수정용 단순 조회 — 조회수 증가 없음, 본인만 호출 가능
     * 수정 페이지 진입 시 getDetail() 대신 이걸 써야 조회수가 올라가지 않음
     */
    public PostResponse getForEdit(String email, Long postId) {
        Post post = getPostWithUser(postId);
        checkAuthor(email, post.getUser().getEmail());
        int commentCount = (int) commentRepository.countByPost_IdAndDeletedFalse(postId);
        return PostResponse.from(post, false, commentCount);
    }

    /** 게시글 수정 (제목/내용/카테고리/연관 선수·팀) */
    @Transactional
    public PostResponse update(String email, Long postId, String deletePin, PostRequest request) {
        Post post = getPostWithUser(postId);
        checkAuthor(email, post.getUser().getEmail());

        // PIN이 설정된 글이면 수정 시에도 PIN 검증
        if (post.getDeletePin() != null) {
            if (deletePin == null || !post.getDeletePin().equals(deletePin)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "삭제 PIN이 올바르지 않습니다");
            }
        }

        // 카테고리를 보내지 않으면 기존 값 유지
        String category = normalizeCategory(request.getCategory(), post.getCategory());
        post.update(request.getTitle(), request.getContent(), category,
                request.getRelatedPlayerId(), request.getRelatedTeamId());

        // 수정은 작성자만 가능하므로 liked 판단 대상도 작성자 본인
        boolean liked = postLikeRepository.existsByPost_IdAndUser_Id(postId, post.getUser().getId());
        int commentCount = (int) commentRepository.countByPost_IdAndDeletedFalse(postId);

        return PostResponse.from(post, liked, commentCount);
    }

    /**
     * 게시글 삭제 (댓글, 대댓글, 좋아요를 함께 정리)
     * PIN이 설정된 글은 deletePin 값이 일치해야 삭제됩니다.
     */
    @Transactional
    public void delete(String email, Long postId, String deletePin) {  // ← 파라미터 추가
        Post post = getPostWithUser(postId);
        checkAuthor(email, post.getUser().getEmail());

        // ── PIN 검증 (설정된 글만) ──────────────────
        if (post.getDeletePin() != null) {
            if (deletePin == null || !post.getDeletePin().equals(deletePin)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "삭제 PIN이 올바르지 않습니다");
            }
        }
        // ────────────────────────────────────────────

        // FK 순서: 댓글 좋아요 → 대댓글 → 댓글 → 게시글 좋아요 → 게시글
        commentLikeRepository.deleteAllByPostId(postId);
        commentRepository.deleteRepliesByPostId(postId);
        commentRepository.deleteAllByPostId(postId);
        postLikeRepository.deleteAllByPostId(postId);
        postRepository.delete(post);
    }

    // ──────────────────────────────────────────────
    // 좋아요
    // ──────────────────────────────────────────────

    /** 게시글 좋아요 토글 */
    @Transactional
    public LikeResponse toggleLike(String email, Long postId) {
        User user = getUser(email);
        if (!postRepository.existsById(postId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "게시글을 찾을 수 없습니다");
        }

        boolean liked;
        if (postLikeRepository.deleteByPostIdAndUserId(postId, user.getId()) > 0) {
            // 좋아요 취소
            postRepository.decreaseLikeCount(postId);
            liked = false;
        } else {
            // 좋아요 추가 (unique(post_id, user_id) 제약이 중복을 막아줌)
            postLikeRepository.save(PostLike.builder()
                    .post(postRepository.getReferenceById(postId))
                    .user(user)
                    .build());
            postRepository.increaseLikeCount(postId);
            liked = true;
        }

        Integer likeCount = postRepository.findLikeCountById(postId);
        return new LikeResponse(liked, likeCount != null ? likeCount : 0);
    }

    // ──────────────────────────────────────────────
    // 내부 헬퍼
    // ──────────────────────────────────────────────

    /** page/size/sort 를 안전한 값으로 정리 (size 상한, 정렬 화이트리스트, 동률 방지용 id 정렬 추가) */
    private Pageable sanitize(Pageable pageable) {
        int size = Math.min(Math.max(pageable.getPageSize(), 1), MAX_PAGE_SIZE);

        List<Sort.Order> orders = pageable.getSort().stream()
                .filter(o -> ALLOWED_SORTS.contains(o.getProperty()))
                .map(o -> new Sort.Order(o.getDirection(), o.getProperty()))
                .collect(Collectors.toCollection(ArrayList::new));

        if (orders.isEmpty()) {
            orders.add(Sort.Order.desc("createdAt"));
        }
        // likeCount 처럼 값이 같은 글이 많은 정렬에서도 페이지 경계가 흔들리지 않게
        orders.add(Sort.Order.desc("id"));

        return PageRequest.of(pageable.getPageNumber(), size, Sort.by(orders));
    }

    private String normalizeCategory(String category, String fallback) {
        if (category == null || category.isBlank()) {
            return fallback;
        }
        String upper = category.trim().toUpperCase();
        if (!CATEGORIES.contains(upper)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "카테고리는 FREE 또는 ANALYSIS 여야 합니다");
        }
        return upper;
    }

    private Set<Long> likedPostIds(Long userId, List<Long> postIds) {
        if (userId == null || postIds.isEmpty()) {
            return Collections.emptySet();
        }
        return new HashSet<>(postLikeRepository.findLikedPostIds(userId, postIds));
    }

    private Map<Long, Long> commentCounts(List<Long> postIds) {
        if (postIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return commentRepository.countByPostIds(postIds).stream()
                .collect(Collectors.toMap(
                        CommentRepository.PostCommentCount::getPostId,
                        CommentRepository.PostCommentCount::getCnt));
    }

    private Post getPostWithUser(Long id) {
        return postRepository.findDetailById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "게시글을 찾을 수 없습니다"));
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "사용자를 찾을 수 없습니다"));
    }

    /** 조회 API용: 비로그인(또는 사라진 계정)이면 null → liked=false 로 처리 */
    private Long findUserId(String email) {
        if (email == null) return null;
        return userRepository.findByEmail(email).map(User::getId).orElse(null);
    }

    private void checkAuthor(String email, String authorEmail) {
        if (!email.equals(authorEmail)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "본인의 게시글만 수정/삭제할 수 있습니다");
        }
    }
}