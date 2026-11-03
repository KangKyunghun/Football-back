package com.mlb.mlb_back.Domain.admin.controller;

import com.mlb.mlb_back.Global.config.DataInitializer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Slf4j
public class AdminController {

    private final DataInitializer dataInitializer;

    @PostMapping("/backfill/positions/{season}")
    public ResponseEntity<String> backfillPositions(@PathVariable int season) {
        dataInitializer.backfillGamePositionsForSeason(season);
        return ResponseEntity.ok("gamePosition 배치 백필 시작");
    }

    @PostMapping("/backfill/decisions/{season}")
    public ResponseEntity<String> backfillDecisions(@PathVariable int season) {
        dataInitializer.backfillDecisionsAsync(season);
        return ResponseEntity.ok("decisions 백필 시작 (백그라운드 실행 중)");
    }

    @PostMapping("/backfill/pitcher-stats/{season}")
    public ResponseEntity<String> backfillPitcherStats(@PathVariable int season) {
        log.info("{}시즌 투수 피홈런/실점 백필 시작", season);
        dataInitializer.backfillPitcherHomeRunsAndRunsAsync(season);
        return ResponseEntity.ok(season + "시즌 백필 시작 (백그라운드 실행 중)");
    }
}