package com.mlb.mlb_back.Domain.community.repository;

import com.mlb.mlb_back.Domain.community.entity.Post;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PostRepository extends JpaRepository<Post, Long>, JpaSpecificationExecutor<Post> {

    // 상세/수정/삭제용: 작성자까지 한 번에 로딩
    @Query("select p from Post p join fetch p.user where p.id = :id")
    Optional<Post> findDetailById(@Param("id") Long id);

    @Query("select p.likeCount from Post p where p.id = :id")
    Integer findLikeCountById(@Param("id") Long id);

    // ── atomic 카운터 갱신 (read-modify-write 경합으로 인한 lost update 방지) ──
    // 실행 후 영속성 컨텍스트를 비우므로, 이후에는 필요한 엔티티를 다시 조회해야 합니다.

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Post p set p.viewCount = coalesce(p.viewCount, 0) + 1 where p.id = :id")
    void increaseViewCount(@Param("id") Long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Post p set p.likeCount = coalesce(p.likeCount, 0) + 1 where p.id = :id")
    void increaseLikeCount(@Param("id") Long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Post p set p.likeCount = case when coalesce(p.likeCount, 0) > 0 then p.likeCount - 1 else 0 end where p.id = :id")
    void decreaseLikeCount(@Param("id") Long id);
}