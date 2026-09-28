package com.mlb.mlb_back.Domain.stat.service;

import com.mlb.mlb_back.Domain.standing.repository.StandingRepository;
import com.mlb.mlb_back.Domain.stat.dto.*;
import com.mlb.mlb_back.Domain.stat.entity.*;
import com.mlb.mlb_back.Domain.stat.repository.*;
import com.mlb.mlb_back.Global.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StatService {

    private final BatterStatRepository batterStatRepository;
    private final PitcherStatRepository pitcherStatRepository;
    private final HotColdZoneRepository hotColdZoneRepository;
    private final SprayDataRepository sprayDataRepository;
    private final PlayerMonthlyStatRepository playerMonthlyStatRepository;
    private final BatterSituationStatRepository batterSituationStatRepository;
    private final BatterVsPitcherRepository batterVsPitcherRepository;
    private final PitchDataRepository pitchDataRepository;
    private final StandingRepository standingRepository;


    // ── 타자 스탯 ─────────────────────────────────────────────

    public List<BatterStatResponse> getBatterStats(Long playerId, String gameType) {
        List<BatterStat> stats = (gameType != null)
                ? batterStatRepository.findByPlayerIdAndGameType(playerId, gameType)
                : batterStatRepository.findByPlayerId(playerId);
        return stats.stream()
                .sorted(Comparator.comparing(s -> -s.getSeason()))
                .map(BatterStatResponse::from)
                .collect(Collectors.toList());
    }

    public BatterStatResponse getBatterStatBySeason(Long playerId, Integer season, String gameType) {
        return batterStatRepository.findByPlayerIdAndSeasonAndGameType(playerId, season, gameType)
                .stream()
                .findFirst()
                .map(BatterStatResponse::from)
                .orElseThrow(() -> ApiException.notFound(
                        "타자 스탯을 찾을 수 없습니다: playerId=" + playerId + ", season=" + season + ", gameType=" + gameType));
    }

    public List<BatterStatResponse> getBatterLeaderboard(Integer season, String gameType, String statType, int limit) {
        boolean needsQualifiedPA = List.of("avg", "obp", "slg", "ops").contains(statType);
        int minAtBats = gameType.equals("R") ? 100 : 10;

        Map<Long, Integer> teamGamesPlayedMap = needsQualifiedPA
                ? standingRepository.findBySeason(season).stream()
                        .collect(Collectors.toMap(
                                s -> s.getTeam().getId(),
                                s -> (s.getWins() != null ? s.getWins() : 0) + (s.getLosses() != null ? s.getLosses() : 0)
                        ))
                : Map.of();

        return batterStatRepository.findBySeasonAndGameType(season, gameType)
                .stream()
                .filter(s -> {
                    if (needsQualifiedPA) {
                        if (s.getPlateAppearances() == null) return false;
                        if (!gameType.equals("R")) {
                            return s.getPlateAppearances() >= 20;
                        }
                        Integer teamGamesPlayed = teamGamesPlayedMap.get(s.getTeam().getId());
                        if (teamGamesPlayed == null || teamGamesPlayed == 0) return false;
                        int qualifiedPA = (int) Math.round(teamGamesPlayed * 3.1);
                        return s.getPlateAppearances() >= qualifiedPA;
                    }
                    return s.getAtBats() != null && s.getAtBats() >= minAtBats;
                })
                .sorted(getBatterLeaderboardComparator(statType))
                .limit(limit)
                .map(BatterStatResponse::from)
                .collect(Collectors.toList());
    }

    public List<BatterStatResponse> getBatterStatsByTeam(Long teamId, Integer season, String gameType) {
        return batterStatRepository.findByTeamIdAndSeasonAndGameType(teamId, season, gameType)
                .stream()
                .map(BatterStatResponse::from)
                .collect(Collectors.toList());
    }

    private Comparator<BatterStat> getBatterLeaderboardComparator(String statType) {
        return switch (statType) {
            case "gamesPlayed" -> Comparator.comparing((BatterStat s) -> s.getGamesPlayed() != null ? s.getGamesPlayed() : 0).reversed();
            case "obp" -> Comparator.comparing((BatterStat s) -> s.getObp() != null ? s.getObp() : 0.0).reversed();
            case "slg" -> Comparator.comparing((BatterStat s) -> s.getSlg() != null ? s.getSlg() : 0.0).reversed();
            case "ops" -> Comparator.comparing((BatterStat s) -> s.getOps() != null ? s.getOps() : 0.0).reversed();
            case "babip" -> Comparator.comparing((BatterStat s) -> s.getBabip() != null ? s.getBabip() : 0.0).reversed();
            case "hits" -> Comparator.comparing((BatterStat s) -> s.getHits() != null ? s.getHits() : 0).reversed();
            case "doubles" -> Comparator.comparing((BatterStat s) -> s.getDoubles() != null ? s.getDoubles() : 0).reversed();
            case "triples" -> Comparator.comparing((BatterStat s) -> s.getTriples() != null ? s.getTriples() : 0).reversed();
            case "homeRuns" -> Comparator.comparing((BatterStat s) -> s.getHomeRuns() != null ? s.getHomeRuns() : 0).reversed();
            case "totalBases" -> Comparator.comparing((BatterStat s) -> s.getTotalBases() != null ? s.getTotalBases() : 0).reversed();
            case "runs" -> Comparator.comparing((BatterStat s) -> s.getRuns() != null ? s.getRuns() : 0).reversed();
            case "rbi" -> Comparator.comparing((BatterStat s) -> s.getRbi() != null ? s.getRbi() : 0).reversed();
            case "walks" -> Comparator.comparing((BatterStat s) -> s.getWalks() != null ? s.getWalks() : 0).reversed();
            case "intentionalWalks" -> Comparator.comparing((BatterStat s) -> s.getIntentionalWalks() != null ? s.getIntentionalWalks() : 0).reversed();
            case "hitByPitch" -> Comparator.comparing((BatterStat s) -> s.getHitByPitch() != null ? s.getHitByPitch() : 0).reversed();
            case "stolenBases" -> Comparator.comparing((BatterStat s) -> s.getStolenBases() != null ? s.getStolenBases() : 0).reversed();
            case "caughtStealing" -> Comparator.comparing((BatterStat s) -> s.getCaughtStealing() != null ? s.getCaughtStealing() : 0).reversed();
            case "strikeOuts" -> Comparator.comparing((BatterStat s) -> s.getStrikeOuts() != null ? s.getStrikeOuts() : 0).reversed();
            case "groundIntoDoublePlay" -> Comparator.comparing((BatterStat s) -> s.getGroundIntoDoublePlay() != null ? s.getGroundIntoDoublePlay() : 0).reversed();
            case "sacBunts" -> Comparator.comparing((BatterStat s) -> s.getSacBunts() != null ? s.getSacBunts() : 0).reversed();
            case "sacFlies" -> Comparator.comparing((BatterStat s) -> s.getSacFlies() != null ? s.getSacFlies() : 0).reversed();
            case "leftOnBase" -> Comparator.comparing((BatterStat s) -> s.getLeftOnBase() != null ? s.getLeftOnBase() : 0).reversed();
            case "groundOuts" -> Comparator.comparing((BatterStat s) -> s.getGroundOuts() != null ? s.getGroundOuts() : 0).reversed();
            case "airOuts" -> Comparator.comparing((BatterStat s) -> s.getAirOuts() != null ? s.getAirOuts() : 0).reversed();
            case "groundOutsToAirOuts" -> Comparator.comparing((BatterStat s) -> s.getGroundOutsToAirOuts() != null ? s.getGroundOutsToAirOuts() : 0.0).reversed();
            case "numberOfPitches" -> Comparator.comparing((BatterStat s) -> s.getNumberOfPitches() != null ? s.getNumberOfPitches() : 0).reversed();
            case "atBatsPerHomeRun" -> Comparator.comparing((BatterStat s) -> s.getAtBatsPerHomeRun() != null ? s.getAtBatsPerHomeRun() : Double.MAX_VALUE);
            case "plateAppearances" -> Comparator.comparing((BatterStat s) -> s.getPlateAppearances() != null ? s.getPlateAppearances() : 0).reversed();
            case "atBats" -> Comparator.comparing((BatterStat s) -> s.getAtBats() != null ? s.getAtBats() : 0).reversed();
            default -> Comparator.comparing((BatterStat s) -> s.getAvg() != null ? s.getAvg() : 0.0).reversed();
        };
    }

    // ── 투수 스탯 ─────────────────────────────────────────────

    public List<PitcherStatResponse> getPitcherStats(Long playerId, String gameType) {
        List<PitcherStat> stats = (gameType != null)
                ? pitcherStatRepository.findByPlayerIdAndGameType(playerId, gameType)
                : pitcherStatRepository.findByPlayerId(playerId);
        return stats.stream()
                .sorted(Comparator.comparing(s -> -s.getSeason()))
                .map(PitcherStatResponse::from)
                .collect(Collectors.toList());
    }

    public PitcherStatResponse getPitcherStatBySeason(Long playerId, Integer season, String gameType) {
        return pitcherStatRepository.findByPlayerIdAndSeasonAndGameType(playerId, season, gameType)
                .stream()
                .findFirst()
                .map(PitcherStatResponse::from)
                .orElseThrow(() -> ApiException.notFound(
                        "투수 스탯을 찾을 수 없습니다: playerId=" + playerId + ", season=" + season + ", gameType=" + gameType));
    }

    public List<PitcherStatResponse> getPitcherLeaderboard(Integer season, String gameType, String statType, int limit) {
        boolean needsQualifiedIP = List.of("era", "whip", "strikeOutPer9", "winPercentage").contains(statType);

        Map<Long, Integer> teamGamesPlayedMap = standingRepository.findBySeason(season).stream()
                .collect(Collectors.toMap(
                        s -> s.getTeam().getId(),
                        s -> (s.getWins() != null ? s.getWins() : 0) + (s.getLosses() != null ? s.getLosses() : 0)
                ));

        return pitcherStatRepository.findBySeasonAndGameType(season, gameType)
                .stream()
                .filter(s -> {
                    if (!needsQualifiedIP) return true;
                    if (s.getInningsPitched() == null) return false;
                    if (!gameType.equals("R")) {
                        return s.getInningsPitched() >= 5.0;
                    }
                    Integer teamGamesPlayed = teamGamesPlayedMap.get(s.getTeam().getId());
                    if (teamGamesPlayed == null || teamGamesPlayed == 0) return false;
                    return s.getInningsPitched() >= teamGamesPlayed;
                })
                .sorted(getPitcherLeaderboardComparator(statType))
                .limit(limit)
                .map(PitcherStatResponse::from)
                .collect(Collectors.toList());
    }

    public List<PitcherStatResponse> getPitcherStatsByTeam(Long teamId, Integer season, String gameType) {
        return pitcherStatRepository.findByTeamIdAndSeasonAndGameType(teamId, season, gameType)
                .stream()
                .map(PitcherStatResponse::from)
                .collect(Collectors.toList());
    }

    private Comparator<PitcherStat> getPitcherLeaderboardComparator(String statType) {
        return switch (statType) {
            case "gamesPlayed" -> Comparator.comparing((PitcherStat s) -> s.getGamesPlayed() != null ? s.getGamesPlayed() : 0).reversed();
            case "wins" -> Comparator.comparing((PitcherStat s) -> s.getWins() != null ? s.getWins() : 0).reversed();
            case "losses" -> Comparator.comparing((PitcherStat s) -> s.getLosses() != null ? s.getLosses() : 0);
            case "saves" -> Comparator.comparing((PitcherStat s) -> s.getSaves() != null ? s.getSaves() : 0).reversed();
            case "saveOpportunities" -> Comparator.comparing((PitcherStat s) -> s.getSaveOpportunities() != null ? s.getSaveOpportunities() : 0).reversed();
            case "blownSaves" -> Comparator.comparing((PitcherStat s) -> s.getBlownSaves() != null ? s.getBlownSaves() : 0).reversed();
            case "holds" -> Comparator.comparing((PitcherStat s) -> s.getHolds() != null ? s.getHolds() : 0).reversed();
            case "winPercentage" -> Comparator.comparing((PitcherStat s) -> s.getWinPercentage() != null ? s.getWinPercentage() : 0.0).reversed();
            case "inningsPitched" -> Comparator.comparing((PitcherStat s) -> s.getInningsPitched() != null ? s.getInningsPitched() : 0.0).reversed();
            case "outs" -> Comparator.comparing((PitcherStat s) -> s.getOuts() != null ? s.getOuts() : 0).reversed();
            case "battersFaced" -> Comparator.comparing((PitcherStat s) -> s.getBattersFaced() != null ? s.getBattersFaced() : 0).reversed();
            case "hitsAllowed" -> Comparator.comparing((PitcherStat s) -> s.getHitsAllowed() != null ? s.getHitsAllowed() : 0).reversed();
            case "homeRunsAllowed" -> Comparator.comparing((PitcherStat s) -> s.getHomeRunsAllowed() != null ? s.getHomeRunsAllowed() : 0).reversed();
            case "doubles" -> Comparator.comparing((PitcherStat s) -> s.getDoubles() != null ? s.getDoubles() : 0).reversed();
            case "triples" -> Comparator.comparing((PitcherStat s) -> s.getTriples() != null ? s.getTriples() : 0).reversed();
            case "groundOuts" -> Comparator.comparing((PitcherStat s) -> s.getGroundOuts() != null ? s.getGroundOuts() : 0).reversed();
            case "airOuts" -> Comparator.comparing((PitcherStat s) -> s.getAirOuts() != null ? s.getAirOuts() : 0).reversed();
            case "groundOutsToAirOuts" -> Comparator.comparing((PitcherStat s) -> s.getGroundOutsToAirOuts() != null ? s.getGroundOutsToAirOuts() : 0.0).reversed();
            case "walks" -> Comparator.comparing((PitcherStat s) -> s.getWalks() != null ? s.getWalks() : 0).reversed();
            case "intentionalWalks" -> Comparator.comparing((PitcherStat s) -> s.getIntentionalWalks() != null ? s.getIntentionalWalks() : 0).reversed();
            case "hitBatsmen" -> Comparator.comparing((PitcherStat s) -> s.getHitBatsmen() != null ? s.getHitBatsmen() : 0).reversed();
            case "runs" -> Comparator.comparing((PitcherStat s) -> s.getRuns() != null ? s.getRuns() : 0).reversed();
            case "earnedRuns" -> Comparator.comparing((PitcherStat s) -> s.getEarnedRuns() != null ? s.getEarnedRuns() : 0).reversed();
            case "strikeOuts" -> Comparator.comparing((PitcherStat s) -> s.getStrikeOuts() != null ? s.getStrikeOuts() : 0).reversed();
            case "numberOfPitches" -> Comparator.comparing((PitcherStat s) -> s.getNumberOfPitches() != null ? s.getNumberOfPitches() : 0).reversed();
            case "strikePercentage" -> Comparator.comparing((PitcherStat s) -> s.getStrikePercentage() != null ? s.getStrikePercentage() : 0.0).reversed();
            case "pitchesPerInning" -> Comparator.comparing((PitcherStat s) -> s.getPitchesPerInning() != null ? s.getPitchesPerInning() : 0.0).reversed();
            case "wildPitches" -> Comparator.comparing((PitcherStat s) -> s.getWildPitches() != null ? s.getWildPitches() : 0).reversed();
            case "sacBunts" -> Comparator.comparing((PitcherStat s) -> s.getSacBunts() != null ? s.getSacBunts() : 0).reversed();
            case "sacFlies" -> Comparator.comparing((PitcherStat s) -> s.getSacFlies() != null ? s.getSacFlies() : 0).reversed();
            case "groundIntoDoublePlay" -> Comparator.comparing((PitcherStat s) -> s.getGroundIntoDoublePlay() != null ? s.getGroundIntoDoublePlay() : 0).reversed();
            case "era" -> Comparator.comparing((PitcherStat s) -> s.getEra() != null ? s.getEra() : 99.0);
            case "whip" -> Comparator.comparing((PitcherStat s) -> s.getWhip() != null ? s.getWhip() : 99.0);
            case "avgAllowed" -> Comparator.comparing((PitcherStat s) -> s.getAvgAllowed() != null ? s.getAvgAllowed() : 99.0);
            case "obpAllowed" -> Comparator.comparing((PitcherStat s) -> s.getObpAllowed() != null ? s.getObpAllowed() : 99.0);
            case "slgAllowed" -> Comparator.comparing((PitcherStat s) -> s.getSlgAllowed() != null ? s.getSlgAllowed() : 99.0);
            case "opsAllowed" -> Comparator.comparing((PitcherStat s) -> s.getOpsAllowed() != null ? s.getOpsAllowed() : 99.0);
            case "babip" -> Comparator.comparing((PitcherStat s) -> s.getBabip() != null ? s.getBabip() : 99.0);
            case "strikeOutPer9" -> Comparator.comparing((PitcherStat s) -> s.getStrikeOutPer9() != null ? s.getStrikeOutPer9() : 0.0).reversed();
            case "walkPer9" -> Comparator.comparing((PitcherStat s) -> s.getWalkPer9() != null ? s.getWalkPer9() : 0.0).reversed();
            case "hitsPer9" -> Comparator.comparing((PitcherStat s) -> s.getHitsPer9() != null ? s.getHitsPer9() : 99.0);
            case "homeRunsPer9" -> Comparator.comparing((PitcherStat s) -> s.getHomeRunsPer9() != null ? s.getHomeRunsPer9() : 0.0).reversed();
            case "runsScoredPer9" -> Comparator.comparing((PitcherStat s) -> s.getRunsScoredPer9() != null ? s.getRunsScoredPer9() : 99.0);
            default -> Comparator.comparing((PitcherStat s) -> s.getEra() != null ? s.getEra() : 99.0);
        };
    }

    // ── 핫콜드존 ──────────────────────────────────────────────

    public HotColdZoneResponse getHotColdZone(Long playerId, Integer season, String gameType) {
        return hotColdZoneRepository.findByPlayerId(playerId).stream()
                .filter(z -> z.getSeason().equals(season) && z.getGameType().equals(gameType))
                .findFirst()
                .map(HotColdZoneResponse::from)
                .orElseThrow(() -> ApiException.notFound(
                        "핫콜드존 데이터를 찾을 수 없습니다: playerId=" + playerId + ", season=" + season + ", gameType=" + gameType));
    }

    public List<HotColdZoneResponse> getHotColdZonesAll(Long playerId) {
        return hotColdZoneRepository.findByPlayerId(playerId).stream()
                .sorted(Comparator.comparing(HotColdZone::getSeason).reversed())
                .map(HotColdZoneResponse::from)
                .collect(Collectors.toList());
    }

    // ── 스프레이차트 ───────────────────────────────────────────

    public List<SprayDataResponse> getSprayData(Long playerId, Integer season, String gameType) {
        List<SprayData> data = switch (gameType) {
            case "R"  -> sprayDataRepository.findByPlayerRegularSeason(playerId, season);
            case "W"  -> sprayDataRepository.findByPlayerWildCard(playerId, season);
            case "D"  -> sprayDataRepository.findByPlayerDivisionSeries(playerId, season);
            case "L"  -> sprayDataRepository.findByPlayerChampionshipSeries(playerId, season);
            case "F"  -> sprayDataRepository.findByPlayerWorldSeries(playerId, season);
            case "PS" -> sprayDataRepository.findByPlayerPostSeason(playerId, season);
            default   -> sprayDataRepository.findByPlayerRegularSeason(playerId, season);
        };
        return data.stream()
                .map(SprayDataResponse::from)
                .collect(Collectors.toList());
    }

    // ── 월간 스탯 ──────────────────────────────────────────────

    public List<PlayerMonthlyStatResponse> getMonthlyStats(Long playerId, Integer season) {
        return playerMonthlyStatRepository.findByPlayerIdAndSeasonOrderByMonth(playerId, season).stream()
                .map(PlayerMonthlyStatResponse::from)
                .collect(Collectors.toList());
    }

    // ── 스플릿 스탯 ────────────────────────────────────────────

    public List<BatterSituationStatResponse> getSituationStats(Long playerId, Integer season, String gameType) {
        return batterSituationStatRepository.findByPlayerIdAndSeason(playerId, season).stream()
                .filter(s -> s.getGameType().equals(gameType))
                .map(BatterSituationStatResponse::from)
                .collect(Collectors.toList());
    }

    public BatterSituationStatResponse getSituationStatBySitCode(Long playerId, Integer season, String sitCode, String gameType) {
        return batterSituationStatRepository.findByPlayerIdAndSeason(playerId, season).stream()
                .filter(s -> s.getSitCode().equals(sitCode) && s.getGameType().equals(gameType))
                .findFirst()
                .map(BatterSituationStatResponse::from)
                .orElseThrow(() -> ApiException.notFound(
                        "스플릿 스탯을 찾을 수 없습니다: playerId=" + playerId + ", sitCode=" + sitCode + ", gameType=" + gameType));
    }

    // ── 타자 vs 투수 ───────────────────────────────────────────

    public List<BatterVsPitcherResponse> getBatterVsPitcher(Long batterId, Integer season, String gameType) {
        return batterVsPitcherRepository.findByBatterIdAndSeason(batterId, season).stream()
                .filter(r -> r.getGameType().equals(gameType))
                .sorted(Comparator.comparing(BatterVsPitcher::getAtBats).reversed())
                .map(BatterVsPitcherResponse::from)
                .collect(Collectors.toList());
    }

    public List<BatterVsPitcherResponse> getPitcherVsBatter(Long pitcherId, Integer season, String gameType) {
        return batterVsPitcherRepository.findByPitcherIdAndSeason(pitcherId, season).stream()
                .filter(r -> r.getGameType().equals(gameType))
                .sorted(Comparator.comparing(BatterVsPitcher::getAtBats).reversed())
                .map(BatterVsPitcherResponse::from)
                .collect(Collectors.toList());
    }

    public BatterVsPitcherResponse getBatterVsPitcherDetail(Long batterId, Long pitcherId, Integer season, String gameType) {
        return batterVsPitcherRepository.findByBatterIdAndSeason(batterId, season).stream()
                .filter(r -> r.getPitcher().getId().equals(pitcherId) && r.getGameType().equals(gameType))
                .findFirst()
                .map(BatterVsPitcherResponse::from)
                .orElseThrow(() -> ApiException.notFound(
                        "타자 vs 투수 데이터를 찾을 수 없습니다: batterId=" + batterId + ", pitcherId=" + pitcherId));
    }

    // ── 타자 vs 팀 / 투수 vs 팀 ───────────────────────────────

    public List<BatterVsTeamResponse> getBatterVsTeam(Long batterId, Integer season, String gameType) {
        List<PitchData> pitches = switch (gameType) {
            case "R"  -> pitchDataRepository.findByBatterRegularSeason(batterId, season);
            case "W"  -> pitchDataRepository.findByBatterWildCard(batterId, season);
            case "D"  -> pitchDataRepository.findByBatterDivisionSeries(batterId, season);
            case "L"  -> pitchDataRepository.findByBatterChampionshipSeries(batterId, season);
            case "F"  -> pitchDataRepository.findByBatterWorldSeries(batterId, season);
            case "PS" -> pitchDataRepository.findByBatterPostSeason(batterId, season);
            default   -> pitchDataRepository.findByBatterRegularSeason(batterId, season);
        };

        Map<Long, List<PitchData>> byTeam = pitches.stream()
                .filter(pd -> pd.getPitcher() != null && pd.getPitcher().getTeam() != null)
                .collect(Collectors.groupingBy(pd -> pd.getPitcher().getTeam().getId()));

        return byTeam.entrySet().stream()
                .map((Map.Entry<Long, List<PitchData>> entry) -> {
                    List<PitchData> group = entry.getValue();
                    PitchData sample = group.get(0);
                    var team = sample.getPitcher().getTeam();

                    int totalPitches = group.size();
                    long atBats = group.stream()
                            .filter(pd -> pd.getEvent() != null && List.of(
                                    "Single", "Double", "Triple", "Home Run",
                                    "Groundout", "Flyout", "Lineout", "Pop Out", "Forceout",
                                    "Strikeout", "Grounded Into DP", "Strikeout Double Play",
                                    "Sac Fly", "Sac Bunt", "Field Error",
                                    "Fielders Choice", "Fielders Choice Out", "Double Play"
                            ).contains(pd.getEvent()))
                            .count();
                    long hits = group.stream()
                            .filter(pd -> pd.getEvent() != null && List.of(
                                    "Single", "Double", "Triple", "Home Run"
                            ).contains(pd.getEvent()))
                            .count();
                    long homeRuns = group.stream()
                            .filter(pd -> "Home Run".equals(pd.getEvent()))
                            .count();
                    long strikeOuts = group.stream()
                            .filter(pd -> pd.getEvent() != null && List.of(
                                    "Strikeout", "Strikeout Double Play"
                            ).contains(pd.getEvent()))
                            .count();
                    long baseOnBalls = group.stream()
                            .filter(pd -> "Walk".equals(pd.getEvent()))
                            .count();
                    Double avg = atBats > 0 ? (double) hits / atBats : null;

                    return BatterVsTeamResponse.builder()
                            .teamId(team.getId())
                            .teamName(team.getName())
                            .teamAbbreviation(team.getAbbreviation())
                            .teamLogoUrl(team.getLogoUrl())
                            .totalPitches(totalPitches)
                            .atBats((int) atBats)
                            .hits((int) hits)
                            .homeRuns((int) homeRuns)
                            .strikeOuts((int) strikeOuts)
                            .baseOnBalls((int) baseOnBalls)
                            .avg(avg != null ? Math.round(avg * 1000.0) / 1000.0 : null)
                            .build();
                })
                .sorted(Comparator.comparing(BatterVsTeamResponse::getAtBats).reversed())
                .collect(Collectors.toList());
    }

    public List<BatterVsTeamResponse> getPitcherVsTeam(Long pitcherId, Integer season, String gameType) {
        List<PitchData> pitches = switch (gameType) {
            case "R"  -> pitchDataRepository.findByPitcherRegularSeason(pitcherId, season);
            case "W"  -> pitchDataRepository.findByPitcherWildCard(pitcherId, season);
            case "D"  -> pitchDataRepository.findByPitcherDivisionSeries(pitcherId, season);
            case "L"  -> pitchDataRepository.findByPitcherChampionshipSeries(pitcherId, season);
            case "F"  -> pitchDataRepository.findByPitcherWorldSeries(pitcherId, season);
            case "PS" -> pitchDataRepository.findByPitcherPostSeason(pitcherId, season);
            default   -> pitchDataRepository.findByPitcherRegularSeason(pitcherId, season);
        };

        Map<Long, List<PitchData>> byTeam = pitches.stream()
                .filter(pd -> pd.getBatter() != null && pd.getBatter().getTeam() != null)
                .collect(Collectors.groupingBy(pd -> pd.getBatter().getTeam().getId()));

        return byTeam.entrySet().stream()
                .map((Map.Entry<Long, List<PitchData>> entry) -> {
                    List<PitchData> group = entry.getValue();
                    PitchData sample = group.get(0);
                    var team = sample.getBatter().getTeam();

                    int totalPitches = group.size();
                    long atBats = group.stream()
                            .filter(pd -> pd.getEvent() != null && List.of(
                                    "Single", "Double", "Triple", "Home Run",
                                    "Groundout", "Flyout", "Lineout", "Pop Out", "Forceout",
                                    "Strikeout", "Grounded Into DP", "Strikeout Double Play",
                                    "Sac Fly", "Sac Bunt", "Field Error",
                                    "Fielders Choice", "Fielders Choice Out", "Double Play"
                            ).contains(pd.getEvent()))
                            .count();
                    long hits = group.stream()
                            .filter(pd -> pd.getEvent() != null && List.of(
                                    "Single", "Double", "Triple", "Home Run"
                            ).contains(pd.getEvent()))
                            .count();
                    long homeRuns = group.stream()
                            .filter(pd -> "Home Run".equals(pd.getEvent()))
                            .count();
                    long strikeOuts = group.stream()
                            .filter(pd -> pd.getEvent() != null && List.of(
                                    "Strikeout", "Strikeout Double Play"
                            ).contains(pd.getEvent()))
                            .count();
                    long baseOnBalls = group.stream()
                            .filter(pd -> "Walk".equals(pd.getEvent()))
                            .count();
                    Double avg = atBats > 0 ? (double) hits / atBats : null;

                    return BatterVsTeamResponse.builder()
                            .teamId(team.getId())
                            .teamName(team.getName())
                            .teamAbbreviation(team.getAbbreviation())
                            .teamLogoUrl(team.getLogoUrl())
                            .totalPitches(totalPitches)
                            .atBats((int) atBats)
                            .hits((int) hits)
                            .homeRuns((int) homeRuns)
                            .strikeOuts((int) strikeOuts)
                            .baseOnBalls((int) baseOnBalls)
                            .avg(avg != null ? Math.round(avg * 1000.0) / 1000.0 : null)
                            .build();
                })
                .sorted(Comparator.comparing(BatterVsTeamResponse::getAtBats).reversed())
                .collect(Collectors.toList());
    }

    // ── 투구 존 / 구종 / RPM ───────────────────────────────────

    public PitchMixResponse getPitchMix(Long pitcherId, Integer season, String gameType) {
        List<PitchData> pitches = switch (gameType) {
            case "R"  -> pitchDataRepository.findByPitcherRegularSeason(pitcherId, season);
            case "W"  -> pitchDataRepository.findByPitcherWildCard(pitcherId, season);
            case "D"  -> pitchDataRepository.findByPitcherDivisionSeries(pitcherId, season);
            case "L"  -> pitchDataRepository.findByPitcherChampionshipSeries(pitcherId, season);
            case "F"  -> pitchDataRepository.findByPitcherWorldSeries(pitcherId, season);
            case "PS" -> pitchDataRepository.findByPitcherPostSeason(pitcherId, season);
            default   -> pitchDataRepository.findByPitcherRegularSeason(pitcherId, season);
        };

        if (pitches.isEmpty()) {
            throw ApiException.notFound(
                    "투구 데이터를 찾을 수 없습니다: pitcherId=" + pitcherId + ", season=" + season + ", gameType=" + gameType);
        }

        int totalPitches = pitches.size();
        PitchData sample = pitches.get(0);
        String playerName = sample.getPitcher() != null ? sample.getPitcher().getFullName() : null;

        // 집계 기준 상수
        Set<String> whiffResults  = Set.of("Swinging Strike", "Swinging Strike (Blocked)", "Missed Bunt");
        Set<String> strikeResults = Set.of(
                "Called Strike", "Swinging Strike", "Swinging Strike (Blocked)",
                "Foul", "Foul Tip", "Foul Bunt", "Missed Bunt",
                "In play, out(s)", "In play, no out", "In play, run(s)"
        );
        Set<String> inPlayResults = Set.of("In play, out(s)", "In play, no out", "In play, run(s)");
        Set<String> hitEvents     = Set.of("Single", "Double", "Triple", "Home Run");

        // 구종별 집계
        Map<String, List<PitchData>> byPitchType = pitches.stream()
                .filter(pd -> pd.getPitchType() != null)
                .collect(Collectors.groupingBy(PitchData::getPitchType));

        List<PitchMixResponse.PitchTypeSummary> pitchTypes = byPitchType.entrySet().stream()
                .map((Map.Entry<String, List<PitchData>> entry) -> {
                    String type = entry.getKey();
                    List<PitchData> group = entry.getValue();
                    int count = group.size();
                    double percentage = (double) count / totalPitches * 100.0;

                    OptionalDouble avgVel = group.stream()
                            .filter(pd -> pd.getVelocity() != null)
                            .mapToDouble(PitchData::getVelocity)
                            .average();
                    OptionalDouble avgSpin = group.stream()
                            .filter(pd -> pd.getSpinRate() != null)
                            .mapToDouble(PitchData::getSpinRate)
                            .average();

                    // 헛스윙률
                    long whiffCount = group.stream()
                            .filter(pd -> pd.getResult() != null && whiffResults.contains(pd.getResult()))
                            .count();
                    double whiffRate = (double) whiffCount / count * 100.0;

                    // 스트라이크%
                    long strikeCount = group.stream()
                            .filter(pd -> pd.getResult() != null && strikeResults.contains(pd.getResult()))
                            .count();
                    double strikeRate = (double) strikeCount / count * 100.0;

                    // 피타율
                    long inPlayCount = group.stream()
                            .filter(pd -> pd.getResult() != null && inPlayResults.contains(pd.getResult()))
                            .count();
                    long hitCount = group.stream()
                            .filter(pd -> pd.getEvent() != null && hitEvents.contains(pd.getEvent()))
                            .count();
                    Double avgBattingAvg = inPlayCount > 0
                            ? Math.round((double) hitCount / inPlayCount * 1000.0) / 1000.0
                            : null;

                    return PitchMixResponse.PitchTypeSummary.builder()
                            .pitchType(type)
                            .count(count)
                            .percentage(Math.round(percentage * 10.0) / 10.0)
                            .avgVelocity(avgVel.isPresent() ? Math.round(avgVel.getAsDouble() * 10.0) / 10.0 : null)
                            .avgSpinRate(avgSpin.isPresent() ? Math.round(avgSpin.getAsDouble() * 10.0) / 10.0 : null)
                            .whiffRate(Math.round(whiffRate * 10.0) / 10.0)
                            .strikeRate(Math.round(strikeRate * 10.0) / 10.0)
                            .avgBattingAvg(avgBattingAvg)
                            .build();
                })
                .sorted(Comparator.comparing(PitchMixResponse.PitchTypeSummary::getCount).reversed())
                .collect(Collectors.toList());

        // 투구 위치 좌표 (result 그룹 포함)
        List<PitchMixResponse.PitchLocationPoint> locations = pitches.stream()
                .filter(pd -> pd.getPlateX() != null && pd.getPlateZ() != null)
                .map((PitchData pd) -> {
                String resultGroup;
                if (pd.getResult() == null) {
                        resultGroup = "Unknown";
                } else if (inPlayResults.contains(pd.getResult())) {
                        resultGroup = "InPlay";
                } else if (strikeResults.contains(pd.getResult())) {
                        resultGroup = "Strike";
                } else {
                        resultGroup = "Ball";
                }
                return PitchMixResponse.PitchLocationPoint.builder()
                        .plateX(pd.getPlateX())
                        .plateZ(pd.getPlateZ())
                        .pitchType(pd.getPitchType())
                        .result(resultGroup)
                        .build();
                })
                .collect(Collectors.toList());

        return PitchMixResponse.builder()
                .playerId(pitcherId)
                .playerName(playerName)
                .season(season)
                .gameType(gameType)
                .totalPitches(totalPitches)
                .pitchTypes(pitchTypes)
                .locations(locations)
                .build();
    }
}