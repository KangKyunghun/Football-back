package com.mlb.mlb_back.Domain.community.repository;

import com.mlb.mlb_back.Domain.community.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    /** 게시글 목록용 댓글 수 집계 결과 */
    interface PostCommentCount {
        Long getPostId();

        Long getCnt();
    }

    // 게시글의 댓글 + 대댓글 전체를 한 번에 (작성자/부모 fetch) → 서비스에서 트리로 조립
    @Query("select c from Comment c join fetch c.user left join fetch c.parent " +
            "where c.post.id = :postId order by c.createdAt asc, c.id asc")
    List<Comment> findAllByPostIdWithUser(@Param("postId") Long postId);

    // 내가 쓴 댓글 (삭제된 것 제외)
    @Query("select c from Comment c join fetch c.user where c.user.id = :userId and c.deleted = false " +
            "order by c.createdAt desc, c.id desc")
    List<Comment> findMine(@Param("userId") Long userId);

    // 특정 댓글에 달린 대댓글 수
    long countByParent_Id(Long parentId);

    // 게시글 상세용 댓글 수 (삭제된 댓글 제외)
    long countByPost_IdAndDeletedFalse(Long postId);

    // 게시글 목록용: 여러 게시글의 댓글 수를 쿼리 1번으로
    @Query("select c.post.id as postId, count(c) as cnt from Comment c " +
            "where c.post.id in :postIds and c.deleted = false group by c.post.id")
    List<PostCommentCount> countByPostIds(@Param("postIds") Collection<Long> postIds);

    @Query("select c.likeCount from Comment c where c.id = :id")
    Integer findLikeCountById(@Param("id") Long id);

    // ── atomic 카운터 갱신 (실행 후 영속성 컨텍스트 clear) ──

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Comment c set c.likeCount = coalesce(c.likeCount, 0) + 1 where c.id = :id")
    void increaseLikeCount(@Param("id") Long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Comment c set c.likeCount = case when coalesce(c.likeCount, 0) > 0 then c.likeCount - 1 else 0 end where c.id = :id")
    void decreaseLikeCount(@Param("id") Long id);

    // ── 게시글 삭제 시 댓글 일괄 삭제 (대댓글 먼저 → 부모 댓글 순서로 FK 위반 방지) ──

    @Modifying(flushAutomatically = true)
    @Query("delete from Comment c where c.post.id = :postId and c.parent is not null")
    void deleteRepliesByPostId(@Param("postId") Long postId);

    @Modifying(flushAutomatically = true)
    @Query("delete from Comment c where c.post.id = :postId")
    void deleteAllByPostId(@Param("postId") Long postId);
}