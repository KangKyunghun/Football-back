package com.mlb.mlb_back.Domain.community.repository;

import com.mlb.mlb_back.Domain.community.entity.PostLike;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface PostLikeRepository extends JpaRepository<PostLike, Long> {

    boolean existsByPost_IdAndUser_Id(Long postId, Long userId);

    // 목록 N건의 liked 여부를 쿼리 1번으로 조회
    @Query("select pl.post.id from PostLike pl where pl.user.id = :userId and pl.post.id in :postIds")
    List<Long> findLikedPostIds(@Param("userId") Long userId, @Param("postIds") Collection<Long> postIds);

    /** 좋아요 취소. 지워진 행 수를 반환하므로 0이면 "원래 좋아요 안 한 상태" */
    @Modifying(flushAutomatically = true)
    @Query("delete from PostLike pl where pl.post.id = :postId and pl.user.id = :userId")
    int deleteByPostIdAndUserId(@Param("postId") Long postId, @Param("userId") Long userId);

    @Modifying(flushAutomatically = true)
    @Query("delete from PostLike pl where pl.post.id = :postId")
    void deleteAllByPostId(@Param("postId") Long postId);
}