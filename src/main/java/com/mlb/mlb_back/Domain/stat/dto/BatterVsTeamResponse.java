package com.mlb.mlb_back.Domain.stat.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class BatterVsTeamResponse {

    private Long teamId;
    private String teamName;
    private String teamAbbreviation;
    private String teamLogoUrl;

    private Integer totalPitches;
    private Integer atBats;
    private Integer hits;
    private Integer homeRuns;
    private Integer strikeOuts;
    private Integer baseOnBalls;
    private Double avg;
}