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

    // ── PS 헬퍼 ───────────────────────────────────────────────

    private List<String> resolveGameTypes(String gameType) {
        return "PS".equals(gameType) ? List.of("W", "D", "L", "F") : List.of(gameType);
    }

    // ── 타자 스탯 ─────────────────────────────────────────────

    public List<BatterStatResponse> getBatterStats(Long playerId, String gameType) {
        List<String> types = resolveGameTypes(gameType);
        List<BatterStat> stats = (gameType != null)
                ? batterStatRepository.findByPlayerIdAndGameTypeIn(playerId, types)
                : batterStatRepository.findByPlayerId(playerId);
        return stats.stream()
                .sorted(Comparator.comparing(s -> -s.getSeason()))
                .map(BatterStatResponse::from)
                .collect(Collectors.toList());
    }

    public BatterStatResponse getBatterStatBySeason(Long playerId, Integer season, String gameType) {
        List<String> types = resolveGameTypes(gameType);
        List<BatterStat> stats = batterStatRepository.findByPlayerIdAndSeasonAndGameTypeIn(playerId, season, types);

        if (stats.isEmpty()) {
                throw ApiException.notFound(
                "타자 스탯을 찾을 수 없습니다: playerId=" + playerId + ", season=" + season + ", gameType=" + gameType);
        }

        if (stats.size() == 1) {
                return BatterStatResponse.from(stats.get(0));
        }

        // PS 합산
        int ab      = stats.stream().mapToInt(s -> s.getAtBats() != null ? s.getAtBats() : 0).sum();
        int hits    = stats.stream().mapToInt(s -> s.getHits() != null ? s.getHits() : 0).sum();
        int hr      = stats.stream().mapToInt(s -> s.getHomeRuns() != null ? s.getHomeRuns() : 0).sum();
        int tb      = stats.stream().mapToInt(s -> s.getTotalBases() != null ? s.getTotalBases() : 0).sum();
        int bb      = stats.stream().mapToInt(s -> s.getWalks() != null ? s.getWalks() : 0).sum();
        int ibb     = stats.stream().mapToInt(s -> s.getIntentionalWalks() != null ? s.getIntentionalWalks() : 0).sum();
        int hbp     = stats.stream().mapToInt(s -> s.getHitByPitch() != null ? s.getHitByPitch() : 0).sum();
        int so      = stats.stream().mapToInt(s -> s.getStrikeOuts() != null ? s.getStrikeOuts() : 0).sum();
        int sb      = stats.stream().mapToInt(s -> s.getStolenBases() != null ? s.getStolenBases() : 0).sum();
        int cs      = stats.stream().mapToInt(s -> s.getCaughtStealing() != null ? s.getCaughtStealing() : 0).sum();
        int sacF    = stats.stream().mapToInt(s -> s.getSacFlies() != null ? s.getSacFlies() : 0).sum();
        int sacB    = stats.stream().mapToInt(s -> s.getSacBunts() != null ? s.getSacBunts() : 0).sum();
        int pa      = stats.stream().mapToInt(s -> s.getPlateAppearances() != null ? s.getPlateAppearances() : 0).sum();
        int games   = stats.stream().mapToInt(s -> s.getGamesPlayed() != null ? s.getGamesPlayed() : 0).sum();
        int doubles_= stats.stream().mapToInt(s -> s.getDoubles() != null ? s.getDoubles() : 0).sum();
        int triples = stats.stream().mapToInt(s -> s.getTriples() != null ? s.getTriples() : 0).sum();
        int runs    = stats.stream().mapToInt(s -> s.getRuns() != null ? s.getRuns() : 0).sum();
        int rbi     = stats.stream().mapToInt(s -> s.getRbi() != null ? s.getRbi() : 0).sum();
        int gidp    = stats.stream().mapToInt(s -> s.getGroundIntoDoublePlay() != null ? s.getGroundIntoDoublePlay() : 0).sum();
        int lob     = stats.stream().mapToInt(s -> s.getLeftOnBase() != null ? s.getLeftOnBase() : 0).sum();
        int np      = stats.stream().mapToInt(s -> s.getNumberOfPitches() != null ? s.getNumberOfPitches() : 0).sum();
        int go      = stats.stream().mapToInt(s -> s.getGroundOuts() != null ? s.getGroundOuts() : 0).sum();
        int ao      = stats.stream().mapToInt(s -> s.getAirOuts() != null ? s.getAirOuts() : 0).sum();

        // 비율 스탯 재계산
        Double avg   = ab > 0 ? Math.round((double) hits / ab * 1000.0) / 1000.0 : null;
        int obpDenom = ab + bb + hbp + sacF;
        Double obp   = obpDenom > 0 ? Math.round((double)(hits + bb + hbp) / obpDenom * 1000.0) / 1000.0 : null;
        Double slg   = ab > 0 ? Math.round((double) tb / ab * 1000.0) / 1000.0 : null;
        Double ops   = (obp != null && slg != null) ? Math.round((obp + slg) * 1000.0) / 1000.0 : null;
        int babipDenom = ab - so - hr + sacF;
        Double babip = babipDenom > 0 ? Math.round((double)(hits - hr) / babipDenom * 1000.0) / 1000.0 : null;
        Double sbPct = (sb + cs) > 0 ? Math.round((double) sb / (sb + cs) * 1000.0) / 1000.0 : null;
        Double goao  = ao > 0 ? Math.round((double) go / ao * 100.0) / 100.0 : null;
        Double abhr  = hr > 0 ? Math.round((double) ab / hr * 10.0) / 10.0 : null;

        BatterStat base = stats.get(0);
        String photoUrl = base.getPlayer().getId() != null
                ? "https://img.mlbstatic.com/mlb-photos/image/upload/d_people:generic:headshot:67:current.png/w_213,q_auto:best/v1/people/"
                + base.getPlayer().getId() + "/headshot/67/current"
                : null;

        return BatterStatResponse.builder()
                .id(base.getId())
                .playerId(playerId)
                .playerName(base.getPlayer().getFullName())
                .playerPhoto(photoUrl)
                .teamId(base.getTeam().getId())
                .teamName(base.getTeam().getName())
                .season(season)
                .gamesPlayed(games)
                .plateAppearances(pa)
                .atBats(ab)
                .hits(hits)
                .doubles(doubles_)
                .triples(triples)
                .homeRuns(hr)
                .totalBases(tb)
                .runs(runs)
                .rbi(rbi)
                .walks(bb)
                .intentionalWalks(ibb)
                .hitByPitch(hbp)
                .stolenBases(sb)
                .caughtStealing(cs)
                .stolenBasePercentage(sbPct)
                .strikeOuts(so)
                .groundIntoDoublePlay(gidp)
                .sacBunts(sacB)
                .sacFlies(sacF)
                .leftOnBase(lob)
                .groundOuts(go)
                .airOuts(ao)
                .groundOutsToAirOuts(goao)
                .numberOfPitches(np)
                .atBatsPerHomeRun(abhr)
                .avg(avg)
                .obp(obp)
                .slg(slg)
                .ops(ops)
                .babip(babip)
                .build();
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

        List<String> types = resolveGameTypes(gameType);
        return batterStatRepository.findBySeasonAndGameTypeIn(season, types)
                .stream()
                .filter(s -> {
                    if (needsQualifiedPA) {
                        if (s.getPlateAppearances() == null) return false;
                        if (!gameType.equals("R")) return s.getPlateAppearances() >= 20;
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
        List<String> types = resolveGameTypes(gameType);
        return batterStatRepository.findByTeamIdAndSeasonAndGameTypeIn(teamId, season, types)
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
        List<String> types = resolveGameTypes(gameType);
        List<PitcherStat> stats = (gameType != null)
                ? pitcherStatRepository.findByPlayerIdAndGameTypeIn(playerId, types)
                : pitcherStatRepository.findByPlayerId(playerId);
        return stats.stream()
                .sorted(Comparator.comparing(s -> -s.getSeason()))
                .map(PitcherStatResponse::from)
                .collect(Collectors.toList());
    }

    public PitcherStatResponse getPitcherStatBySeason(Long playerId, Integer season, String gameType) {
        List<String> types = resolveGameTypes(gameType);
        List<PitcherStat> stats = pitcherStatRepository.findByPlayerIdAndSeasonAndGameTypeIn(playerId, season, types);

        if (stats.isEmpty()) {
                throw ApiException.notFound(
                "투수 스탯을 찾을 수 없습니다: playerId=" + playerId + ", season=" + season + ", gameType=" + gameType);
        }

        if (stats.size() == 1) {
                return PitcherStatResponse.from(stats.get(0));
        }

        // PS 합산 — 누적 스탯
        int games    = stats.stream().mapToInt(s -> s.getGamesPlayed() != null ? s.getGamesPlayed() : 0).sum();
        int started  = stats.stream().mapToInt(s -> s.getGamesStarted() != null ? s.getGamesStarted() : 0).sum();
        int pitched  = stats.stream().mapToInt(s -> s.getGamesPitched() != null ? s.getGamesPitched() : 0).sum();
        int finished = stats.stream().mapToInt(s -> s.getGamesFinished() != null ? s.getGamesFinished() : 0).sum();
        int cg       = stats.stream().mapToInt(s -> s.getCompleteGames() != null ? s.getCompleteGames() : 0).sum();
        int sho      = stats.stream().mapToInt(s -> s.getShutouts() != null ? s.getShutouts() : 0).sum();
        int wins     = stats.stream().mapToInt(s -> s.getWins() != null ? s.getWins() : 0).sum();
        int losses   = stats.stream().mapToInt(s -> s.getLosses() != null ? s.getLosses() : 0).sum();
        int saves    = stats.stream().mapToInt(s -> s.getSaves() != null ? s.getSaves() : 0).sum();
        int saveOpp  = stats.stream().mapToInt(s -> s.getSaveOpportunities() != null ? s.getSaveOpportunities() : 0).sum();
        int blown    = stats.stream().mapToInt(s -> s.getBlownSaves() != null ? s.getBlownSaves() : 0).sum();
        int holds    = stats.stream().mapToInt(s -> s.getHolds() != null ? s.getHolds() : 0).sum();
        int outs     = stats.stream().mapToInt(s -> s.getOuts() != null ? s.getOuts() : 0).sum();
        int bf       = stats.stream().mapToInt(s -> s.getBattersFaced() != null ? s.getBattersFaced() : 0).sum();
        int hitsAll  = stats.stream().mapToInt(s -> s.getHitsAllowed() != null ? s.getHitsAllowed() : 0).sum();
        int hrAll    = stats.stream().mapToInt(s -> s.getHomeRunsAllowed() != null ? s.getHomeRunsAllowed() : 0).sum();
        int dbl      = stats.stream().mapToInt(s -> s.getDoubles() != null ? s.getDoubles() : 0).sum();
        int tri      = stats.stream().mapToInt(s -> s.getTriples() != null ? s.getTriples() : 0).sum();
        int tbAll    = stats.stream().mapToInt(s -> s.getTotalBasesAllowed() != null ? s.getTotalBasesAllowed() : 0).sum();
        int go       = stats.stream().mapToInt(s -> s.getGroundOuts() != null ? s.getGroundOuts() : 0).sum();
        int ao       = stats.stream().mapToInt(s -> s.getAirOuts() != null ? s.getAirOuts() : 0).sum();
        int bb       = stats.stream().mapToInt(s -> s.getWalks() != null ? s.getWalks() : 0).sum();
        int ibb      = stats.stream().mapToInt(s -> s.getIntentionalWalks() != null ? s.getIntentionalWalks() : 0).sum();
        int hbp      = stats.stream().mapToInt(s -> s.getHitBatsmen() != null ? s.getHitBatsmen() : 0).sum();
        int runs     = stats.stream().mapToInt(s -> s.getRuns() != null ? s.getRuns() : 0).sum();
        int er       = stats.stream().mapToInt(s -> s.getEarnedRuns() != null ? s.getEarnedRuns() : 0).sum();
        int so       = stats.stream().mapToInt(s -> s.getStrikeOuts() != null ? s.getStrikeOuts() : 0).sum();
        int strikes  = stats.stream().mapToInt(s -> s.getStrikes() != null ? s.getStrikes() : 0).sum();
        int np       = stats.stream().mapToInt(s -> s.getNumberOfPitches() != null ? s.getNumberOfPitches() : 0).sum();
        int wp       = stats.stream().mapToInt(s -> s.getWildPitches() != null ? s.getWildPitches() : 0).sum();
        int sacB     = stats.stream().mapToInt(s -> s.getSacBunts() != null ? s.getSacBunts() : 0).sum();
        int sacF     = stats.stream().mapToInt(s -> s.getSacFlies() != null ? s.getSacFlies() : 0).sum();
        int gidp     = stats.stream().mapToInt(s -> s.getGroundIntoDoublePlay() != null ? s.getGroundIntoDoublePlay() : 0).sum();

        // 이닝 계산
        double ip        = outs / 3 + (outs % 3) / 10.0;
        double ipForCalc = outs / 3.0;

        // 비율 스탯 재계산
        Double era      = ipForCalc > 0 ? Math.round(er / ipForCalc * 9 * 100.0) / 100.0 : null;
        Double whip     = ipForCalc > 0 ? Math.round((bb + hitsAll) / ipForCalc * 100.0) / 100.0 : null;
        Double winPct   = (wins + losses) > 0 ? Math.round((double) wins / (wins + losses) * 1000.0) / 1000.0 : null;
        Double goao     = ao > 0 ? Math.round((double) go / ao * 100.0) / 100.0 : null;
        Double so9      = ipForCalc > 0 ? Math.round(so / ipForCalc * 9 * 100.0) / 100.0 : null;
        Double bb9      = ipForCalc > 0 ? Math.round(bb / ipForCalc * 9 * 100.0) / 100.0 : null;
        Double h9       = ipForCalc > 0 ? Math.round(hitsAll / ipForCalc * 9 * 100.0) / 100.0 : null;
        Double hr9      = ipForCalc > 0 ? Math.round(hrAll / ipForCalc * 9 * 100.0) / 100.0 : null;
        Double r9       = ipForCalc > 0 ? Math.round(runs / ipForCalc * 9 * 100.0) / 100.0 : null;
        Double sowalk   = bb > 0 ? Math.round((double) so / bb * 100.0) / 100.0 : null;
        Double ppi      = ipForCalc > 0 ? Math.round(np / ipForCalc * 100.0) / 100.0 : null;
        Double strikePct = np > 0 ? Math.round((double) strikes / np * 1000.0) / 1000.0 : null;

        // 피안타율/출루율/장타율 계산 (AB 근사: bf - bb - hbp - sacF)
        int abApprox  = bf - bb - hbp - sacF;
        int obpDenom  = abApprox + bb + hbp + sacF;
        Double avgAll = abApprox > 0 ? Math.round((double) hitsAll / abApprox * 1000.0) / 1000.0 : null;
        Double obpAll = obpDenom > 0 ? Math.round((double)(hitsAll + bb + hbp) / obpDenom * 1000.0) / 1000.0 : null;
        Double slgAll = abApprox > 0 ? Math.round((double) tbAll / abApprox * 1000.0) / 1000.0 : null;
        Double opsAll = (obpAll != null && slgAll != null) ? Math.round((obpAll + slgAll) * 1000.0) / 1000.0 : null;
        int babipDenom = abApprox - so - hrAll + sacF;
        Double babip  = babipDenom > 0 ? Math.round((double)(hitsAll - hrAll) / babipDenom * 1000.0) / 1000.0 : null;

        PitcherStat base = stats.get(0);
        String photoUrl = base.getPlayer().getId() != null
                ? "https://img.mlbstatic.com/mlb-photos/image/upload/d_people:generic:headshot:67:current.png/w_213,q_auto:best/v1/people/"
                + base.getPlayer().getId() + "/headshot/67/current"
                : null;

        return PitcherStatResponse.builder()
                .id(base.getId())
                .playerId(playerId)
                .playerName(base.getPlayer().getFullName())
                .playerPhoto(photoUrl)
                .teamId(base.getTeam().getId())
                .teamName(base.getTeam().getName())
                .season(season)
                .gamesPlayed(games)
                .gamesStarted(started)
                .gamesPitched(pitched)
                .gamesFinished(finished)
                .completeGames(cg)
                .shutouts(sho)
                .wins(wins)
                .losses(losses)
                .saves(saves)
                .saveOpportunities(saveOpp)
                .blownSaves(blown)
                .holds(holds)
                .winPercentage(winPct)
                .inningsPitched(ip)
                .outs(outs)
                .battersFaced(bf)
                .hitsAllowed(hitsAll)
                .homeRunsAllowed(hrAll)
                .doubles(dbl)
                .triples(tri)
                .groundOuts(go)
                .airOuts(ao)
                .groundOutsToAirOuts(goao)
                .walks(bb)
                .intentionalWalks(ibb)
                .hitBatsmen(hbp)
                .runs(runs)
                .earnedRuns(er)
                .strikeOuts(so)
                .numberOfPitches(np)
                .strikePercentage(strikePct)
                .pitchesPerInning(ppi)
                .wildPitches(wp)
                .sacBunts(sacB)
                .sacFlies(sacF)
                .groundIntoDoublePlay(gidp)
                .era(era)
                .whip(whip)
                .avgAllowed(avgAll)
                .obpAllowed(obpAll)
                .slgAllowed(slgAll)
                .opsAllowed(opsAll)
                .babip(babip)
                .strikeOutPer9(so9)
                .walkPer9(bb9)
                .hitsPer9(h9)
                .homeRunsPer9(hr9)
                .runsScoredPer9(r9)
                .strikeoutWalkRatio(sowalk)
                .build();
        }

    public List<PitcherStatResponse> getPitcherLeaderboard(Integer season, String gameType, String statType, int limit) {
        boolean needsQualifiedIP = List.of("era", "whip", "strikeOutPer9", "winPercentage").contains(statType);

        Map<Long, Integer> teamGamesPlayedMap = standingRepository.findBySeason(season).stream()
                .collect(Collectors.toMap(
                        s -> s.getTeam().getId(),
                        s -> (s.getWins() != null ? s.getWins() : 0) + (s.getLosses() != null ? s.getLosses() : 0)
                ));

        List<String> types = resolveGameTypes(gameType);
        return pitcherStatRepository.findBySeasonAndGameTypeIn(season, types)
                .stream()
                .filter(s -> {
                    if (!needsQualifiedIP) return true;
                    if (s.getInningsPitched() == null) return false;
                    if (!gameType.equals("R")) return s.getInningsPitched() >= 5.0;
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
        List<String> types = resolveGameTypes(gameType);
        return pitcherStatRepository.findByTeamIdAndSeasonAndGameTypeIn(teamId, season, types)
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
        List<String> types = resolveGameTypes(gameType);
        return hotColdZoneRepository.findByPlayerIdAndGameTypeIn(playerId, types).stream()
                .filter(z -> z.getSeason().equals(season))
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
        List<String> types = resolveGameTypes(gameType);
        return batterSituationStatRepository.findByPlayerIdAndSeason(playerId, season).stream()
                .filter(s -> types.contains(s.getGameType()))
                .map(BatterSituationStatResponse::from)
                .collect(Collectors.toList());
    }

    public BatterSituationStatResponse getSituationStatBySitCode(Long playerId, Integer season, String sitCode, String gameType) {
        List<String> types = resolveGameTypes(gameType);
        return batterSituationStatRepository.findByPlayerIdAndSeason(playerId, season).stream()
                .filter(s -> s.getSitCode().equals(sitCode) && types.contains(s.getGameType()))
                .findFirst()
                .map(BatterSituationStatResponse::from)
                .orElseThrow(() -> ApiException.notFound(
                        "스플릿 스탯을 찾을 수 없습니다: playerId=" + playerId + ", sitCode=" + sitCode + ", gameType=" + gameType));
    }

    // ── 타자 vs 투수 ───────────────────────────────────────────

    public List<BatterVsPitcherResponse> getBatterVsPitcher(Long batterId, Integer season, String gameType) {
        List<String> types = resolveGameTypes(gameType);
        return batterVsPitcherRepository.findByBatterIdAndSeason(batterId, season).stream()
                .filter(r -> types.contains(r.getGameType()))
                .sorted(Comparator.comparing(BatterVsPitcher::getAtBats).reversed())
                .map(BatterVsPitcherResponse::from)
                .collect(Collectors.toList());
    }

    public List<BatterVsPitcherResponse> getPitcherVsBatter(Long pitcherId, Integer season, String gameType) {
        List<String> types = resolveGameTypes(gameType);
        return batterVsPitcherRepository.findByPitcherIdAndSeason(pitcherId, season).stream()
                .filter(r -> types.contains(r.getGameType()))
                .sorted(Comparator.comparing(BatterVsPitcher::getAtBats).reversed())
                .map(BatterVsPitcherResponse::from)
                .collect(Collectors.toList());
    }

    public BatterVsPitcherResponse getBatterVsPitcherDetail(Long batterId, Long pitcherId, Integer season, String gameType) {
        List<String> types = resolveGameTypes(gameType);
        return batterVsPitcherRepository.findByBatterIdAndSeason(batterId, season).stream()
                .filter(r -> r.getPitcher().getId().equals(pitcherId) && types.contains(r.getGameType()))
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

        Set<String> whiffResults  = Set.of("Swinging Strike", "Swinging Strike (Blocked)", "Missed Bunt");
        Set<String> strikeResults = Set.of(
                "Called Strike", "Swinging Strike", "Swinging Strike (Blocked)",
                "Foul", "Foul Tip", "Foul Bunt", "Missed Bunt",
                "In play, out(s)", "In play, no out", "In play, run(s)"
        );
        Set<String> inPlayResults = Set.of("In play, out(s)", "In play, no out", "In play, run(s)");
        Set<String> hitEvents     = Set.of("Single", "Double", "Triple", "Home Run");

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

                    long whiffCount = group.stream()
                            .filter(pd -> pd.getResult() != null && whiffResults.contains(pd.getResult()))
                            .count();
                    double whiffRate = (double) whiffCount / count * 100.0;

                    long strikeCount = group.stream()
                            .filter(pd -> pd.getResult() != null && strikeResults.contains(pd.getResult()))
                            .count();
                    double strikeRate = (double) strikeCount / count * 100.0;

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