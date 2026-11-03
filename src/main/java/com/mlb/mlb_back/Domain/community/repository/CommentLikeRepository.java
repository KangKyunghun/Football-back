package com.mlb.mlb_back.Domain.community.repository;

import com.mlb.mlb_back.Domain.community.entity.CommentLike;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface CommentLikeRepository extends JpaRepository<CommentLike, Long> {

    boolean existsByComment_IdAndUser_Id(Long commentId, Long userId);

    @Query("select cl.comment.id from CommentLike cl where cl.user.id = :userId and cl.comment.id in :commentIds")
    List<Long> findLikedCommentIds(@Param("userId") Long userId, @Param("commentIds") Collection<Long> commentIds);

    /** 좋아요 취소. 지워진 행 수를 반환하므로 0이면 "원래 좋아요 안 한 상태" */
    @Modifying(flushAutomatically = true)
    @Query("delete from CommentLike cl where cl.comment.id = :commentId and cl.user.id = :userId")
    int deleteByCommentIdAndUserId(@Param("commentId") Long commentId, @Param("userId") Long userId);

    @Modifying(flushAutomatically = true)
    @Query("delete from CommentLike cl where cl.comment.id = :commentId")
    void deleteAllByCommentId(@Param("commentId") Long commentId);

    // 게시글 삭제 시 그 글의 모든 댓글 좋아요 제거
    @Modifying(flushAutomatically = true)
    @Query("delete from CommentLike cl where cl.comment.id in (select c.id from Comment c where c.post.id = :postId)")
    void deleteAllByPostId(@Param("postId") Long postId);
}