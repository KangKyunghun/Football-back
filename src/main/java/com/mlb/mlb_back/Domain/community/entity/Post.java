package com.mlb.mlb_back.Domain.community.entity;

import com.mlb.mlb_back.Domain.user.entity.User;
import com.mlb.mlb_back.Global.common.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "post")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class Post extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(length = 20)
    private String category;    // FREE, ANALYSIS, PLAYER, TEAM

    @Column(name = "related_player_id")
    private Long relatedPlayerId;

    @Column(name = "related_team_id")
    private Long relatedTeamId;

    @Builder.Default
    @Column(name = "like_count")
    private Integer likeCount = 0;

    @Builder.Default
    @Column(name = "view_count")
    private Integer viewCount = 0;

    /** 삭제용 PIN (4자리 숫자, nullable — 기존 글 호환) */
    @Column(name = "delete_pin", length = 4)
    private String deletePin;

    public void update(String title, String content, String category,
                       Long relatedPlayerId, Long relatedTeamId) {
        this.title = title;
        this.content = content;
        this.category = category;
        this.relatedPlayerId = relatedPlayerId;
        this.relatedTeamId = relatedTeamId;
    }
}