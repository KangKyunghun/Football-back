package com.mlb.mlb_back.Domain.stat.dto;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class PitchMixResponse {

    private Long playerId;
    private String playerName;
    private Integer season;
    private String gameType;
    private Integer totalPitches;

    /** 구종별 사용 비율 / 평균 구속 / 평균 회전수 */
    private List<PitchTypeSummary> pitchTypes;

    /** 투구 존 시각화용 좌표 목록 (plateX/plateZ 기준 산점도) */
    private List<PitchLocationPoint> locations;

    @Getter
    @Builder
    public static class PitchLocationPoint {
        private Double plateX;
        private Double plateZ;
        private String pitchType;
        private String result;
    }

    @Getter
    @Builder
    public static class PitchTypeSummary {
        private String pitchType;
        private Integer count;
        private Double percentage;      // 0~100
        private Double avgVelocity;     // mph
        private Double avgSpinRate;     // rpm
        private Double whiffRate;       // 헛스윙률 (0~100)
        private Double strikeRate;      // 스트라이크% (0~100)
        private Double avgBattingAvg;   // 피타율 (0~1, 소수점 3자리)
    }
}