package com.mlb.mlb_back.Domain.community.repository;

import com.mlb.mlb_back.Domain.community.dto.PostSearchCondition;
import com.mlb.mlb_back.Domain.community.dto.PostSearchType;
import com.mlb.mlb_back.Domain.community.entity.Post;
import com.mlb.mlb_back.Domain.user.entity.User;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

/**
 * 게시글 목록의 검색/필터 조건을 동적으로 조합합니다.
 * (카테고리 + 키워드 + 선수/팀 + 작성자 를 한 번에 AND 로 결합)
 */
public final class PostSpecifications {

    private PostSpecifications() {
    }

    public static Specification<Post> from(PostSearchCondition cond) {
        return (root, query, cb) -> {
            // 작성자(User)는 목록에서 항상 쓰이므로 fetch join 으로 N+1 방지
            Join<Post, User> user = joinUser(root, query);
            List<Predicate> predicates = new ArrayList<>();

            if (hasText(cond.category())) {
                predicates.add(cb.equal(root.get("category"), cond.category().trim().toUpperCase()));
            }
            if (cond.playerId() != null) {
                predicates.add(cb.equal(root.get("relatedPlayerId"), cond.playerId()));
            }
            if (cond.teamId() != null) {
                predicates.add(cb.equal(root.get("relatedTeamId"), cond.teamId()));
            }
            if (cond.authorId() != null) {
                predicates.add(cb.equal(user.get("id"), cond.authorId()));
            }

            if (hasText(cond.keyword())) {
                String pattern = "%" + escapeLike(cond.keyword().trim().toLowerCase()) + "%";
                PostSearchType type = cond.searchType() != null ? cond.searchType() : PostSearchType.TITLE_CONTENT;

                Predicate title = cb.like(cb.lower(root.<String>get("title")), pattern, '\\');
                Predicate content = cb.like(cb.lower(root.<String>get("content")), pattern, '\\');
                Predicate author = cb.like(cb.lower(user.<String>get("nickname")), pattern, '\\');

                switch (type) {
                    case TITLE -> predicates.add(title);
                    case AUTHOR -> predicates.add(author);
                    case TITLE_CONTENT -> predicates.add(cb.or(title, content));
                }
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    /** 본 쿼리에서는 fetch join, count 쿼리에서는 일반 join (count 에 fetch 는 불가) */
    @SuppressWarnings("unchecked")
    private static Join<Post, User> joinUser(Root<Post> root, CriteriaQuery<?> query) {
        Class<?> resultType = query.getResultType();
        if (resultType != Long.class && resultType != long.class) {
            return (Join<Post, User>) (Join<?, ?>) root.fetch("user", JoinType.INNER);
        }
        return root.join("user", JoinType.INNER);
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    // LIKE 와일드카드(% _)와 이스케이프 문자를 사용자 입력에서 무력화
    private static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}