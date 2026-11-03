package com.mlb.mlb_back.Domain.community.service;

import com.mlb.mlb_back.Domain.community.dto.CommentRequest;
import com.mlb.mlb_back.Domain.community.dto.CommentResponse;
import com.mlb.mlb_back.Domain.community.dto.LikeResponse;
import com.mlb.mlb_back.Domain.community.entity.Comment;
import com.mlb.mlb_back.Domain.community.entity.CommentLike;
import com.mlb.mlb_back.Domain.community.repository.CommentLikeRepository;
import com.mlb.mlb_back.Domain.community.repository.CommentRepository;
import com.mlb.mlb_back.Domain.community.repository.PostRepository;
import com.mlb.mlb_back.Domain.user.entity.User;
import com.mlb.mlb_back.Domain.user.repository.UserRepository;
import com.mlb.mlb_back.Global.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommentService {

    private final CommentRepository commentRepository;
    private final CommentLikeRepository commentLikeRepository;
    private final PostRepository postRepository;
    private final UserRepository userRepository;

    // ──────────────────────────────────────────────
    // 댓글 CRUD
    // ──────────────────────────────────────────────

    /** 댓글 작성 (parentId 없으면 댓글, 있으면 대댓글) */
    @Transactional
    public CommentResponse create(String email, Long postId, CommentRequest request) {
        User user = getUser(email);
        if (!postRepository.existsById(postId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "게시글을 찾을 수 없습니다");
        }

        Comment parent = null;
        if (request.getParentId() != null) {
            parent = getComment(request.getParentId());
            // 다른 게시글의 댓글에 대댓글을 다는 요청 차단
            if (!parent.getPost().getId().equals(postId)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "같은 게시글의 댓글에만 답글을 달 수 있습니다");
            }
            // 대댓글의 대댓글은 허용하지 않음
            if (parent.getParent() != null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "대댓글에는 답글을 달 수 없습니다");
            }
            if (parent.isDeleted()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "삭제된 댓글에는 답글을 달 수 없습니다");
            }
        }

        Comment comment = Comment.builder()
                .post(postRepository.getReferenceById(postId))
                .user(user)
                .parent(parent)
                .content(request.getContent())
                .likeCount(0)
                .build();

        return CommentResponse.from(commentRepository.save(comment), false);
    }

    /** 게시글의 댓글 목록 (댓글 + 대댓글 트리 구조) — 쿼리 2~3번으로 처리 */
    public List<CommentResponse> getComments(String email, Long postId) {
        Long userId = findUserId(email);

        List<Comment> all = commentRepository.findAllByPostIdWithUser(postId);
        Set<Long> likedIds = likedCommentIds(userId, all);

        // 최상위 댓글 (작성 순서 유지)
        Map<Long, CommentResponse> roots = new LinkedHashMap<>();
        List<Comment> replies = new ArrayList<>();
        for (Comment c : all) {
            if (c.getParent() == null) {
                CommentResponse root = CommentResponse.from(c, likedIds.contains(c.getId()));
                root.setReplies(new ArrayList<>());
                roots.put(c.getId(), root);
            } else {
                replies.add(c);
            }
        }

        // 대댓글을 부모 아래에 붙이기
        for (Comment reply : replies) {
            CommentResponse parent = roots.get(reply.getParent().getId());
            if (parent != null) {
                parent.getReplies().add(CommentResponse.from(reply, likedIds.contains(reply.getId())));
            }
        }

        return new ArrayList<>(roots.values());
    }

    /** 내가 쓴 댓글 */
    public List<CommentResponse> getMyComments(String email) {
        User user = getUser(email);
        List<Comment> mine = commentRepository.findMine(user.getId());
        Set<Long> likedIds = likedCommentIds(user.getId(), mine);

        return mine.stream()
                .map(c -> CommentResponse.from(c, likedIds.contains(c.getId())))
                .toList();
    }

    /** 댓글 수정 */
    @Transactional
    public CommentResponse update(String email, Long commentId, CommentRequest request) {
        Comment comment = getComment(commentId);
        checkAuthor(email, comment.getUser().getEmail());
        if (comment.isDeleted()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "삭제된 댓글은 수정할 수 없습니다");
        }

        comment.update(request.getContent());

        boolean liked = commentLikeRepository.existsByComment_IdAndUser_Id(commentId, comment.getUser().getId());
        return CommentResponse.from(comment, liked);
    }

    /**
     * 댓글 삭제
     * - 대댓글이 달린 최상위 댓글: soft delete ("삭제된 댓글입니다"로 표시, 대댓글은 유지)
     * - 그 외: 좋아요와 함께 실제 삭제
     * - 마지막 대댓글이 지워졌고 부모가 이미 soft delete 상태면 부모도 같이 정리
     */
    @Transactional
    public void delete(String email, Long commentId) {
        Comment comment = getComment(commentId);
        checkAuthor(email, comment.getUser().getEmail());
        if (comment.isDeleted()) {
            return; // 이미 삭제 처리됨
        }

        if (comment.getParent() == null) {
            if (commentRepository.countByParent_Id(commentId) > 0) {
                comment.softDelete();
            } else {
                hardDelete(comment);
            }
            return;
        }

        Comment parent = comment.getParent();
        hardDelete(comment);
        if (parent.isDeleted() && commentRepository.countByParent_Id(parent.getId()) == 0) {
            hardDelete(parent);
        }
    }

    // ──────────────────────────────────────────────
    // 좋아요
    // ──────────────────────────────────────────────

    /** 댓글 좋아요 토글 */
    @Transactional
    public LikeResponse toggleLike(String email, Long commentId) {
        User user = getUser(email);
        Comment comment = getComment(commentId);
        if (comment.isDeleted()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "삭제된 댓글에는 좋아요를 누를 수 없습니다");
        }

        boolean liked;
        if (commentLikeRepository.deleteByCommentIdAndUserId(commentId, user.getId()) > 0) {
            // 좋아요 취소
            commentRepository.decreaseLikeCount(commentId);
            liked = false;
        } else {
            // 좋아요 추가 (unique(comment_id, user_id) 제약이 중복을 막아줌)
            commentLikeRepository.save(CommentLike.builder().comment(comment).user(user).build());
            commentRepository.increaseLikeCount(commentId);
            liked = true;
        }

        Integer likeCount = commentRepository.findLikeCountById(commentId);
        return new LikeResponse(liked, likeCount != null ? likeCount : 0);
    }

    // ──────────────────────────────────────────────
    // 내부 헬퍼
    // ──────────────────────────────────────────────

    private void hardDelete(Comment comment) {
        commentLikeRepository.deleteAllByCommentId(comment.getId());
        commentRepository.delete(comment);
    }

    private Set<Long> likedCommentIds(Long userId, List<Comment> comments) {
        if (userId == null || comments.isEmpty()) {
            return Collections.emptySet();
        }
        List<Long> ids = comments.stream().map(Comment::getId).toList();
        return new HashSet<>(commentLikeRepository.findLikedCommentIds(userId, ids));
    }

    private Comment getComment(Long id) {
        return commentRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "댓글을 찾을 수 없습니다"));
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
            throw new ApiException(HttpStatus.FORBIDDEN, "본인의 댓글만 수정/삭제할 수 있습니다");
        }
    }
}