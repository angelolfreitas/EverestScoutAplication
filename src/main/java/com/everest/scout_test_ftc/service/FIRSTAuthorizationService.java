package com.everest.scout_test_ftc.service;

import com.everest.scout_test_ftc.entity.DTO.TeamOPR;
import com.everest.scout_test_ftc.entity.DTO.TeamScore;
import org.apache.commons.math4.legacy.linear.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

@Service
public class FIRSTAuthorizationService {
    @Value("${ftc.username}")
    private String user;
    @Value("${ftc.password}")
    private String token;
    @Value("${ftc.url}")
    private String baseUrl;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public List<TeamOPR> calculateOPR(String year, String event, boolean hasPenalities){

        String response = response(year, "/matches/" + event + "?tournamentLevel=qual");
        List<Integer> teams = teamNumbers(year, event);
        Map<Integer, Integer> teamToIndex = indexTeams(teams);

        JsonNode root = MAPPER.readTree(response);
        JsonNode matches = root.path("matches");


        double[][] aMatrix = constructAMatrix(matches, teamToIndex);
        double[] vector = sumVector(matches, teamToIndex, hasPenalities);

        if(aMatrix.length==0) throw new RuntimeException("Tamanho insuficiente");

        RealMatrix matchPlan = MatrixUtils.createRealMatrix(aMatrix);
        RealMatrix columnScores = MatrixUtils.createColumnRealMatrix(vector);

        DecompositionSolver solver = new SingularValueDecomposition(matchPlan).getSolver();
        RealMatrix OPR = solver.solve(columnScores);

        return constructOpr(teams, OPR);

    }

    public List<Integer> teamNumbers(String year, String event){
        try {
            String response = response(year,
                    "/teams?eventCode=" + event);
            return parseTeamNumbers(response);

        } catch (Exception e) {
            throw new RuntimeException(e.getMessage());
        }
    }
    public List<TeamScore> calculateTotalScores(JsonNode matches, boolean hasPenalities){
        if(!matches.isArray()) return List.of();

        Map<Integer, Integer> sums = StreamSupport.stream(matches.spliterator(), false)
                .flatMap(match -> {
                    AtomicInteger scoreRed = new AtomicInteger(
                            match.path("scoreRedFinal").asInt());
                    AtomicInteger scoreBlue = new AtomicInteger(
                            match.path("scoreBlueFinal").asInt());
                    if (scoreRed.get() == 0 && scoreBlue.get() == 0) return Stream.empty();
                    if(hasPenalities){
                        scoreRed.addAndGet(-match.path("scoreBlueFoul").asInt());
                        scoreBlue.addAndGet(-match.path("scoreRedFoul").asInt());
                    }
                    return StreamSupport.stream(match.path("teams").spliterator(), false)
                            .map(teamNode -> {
                                int teamNum = teamNode.path("teamNumber").asInt();
                                String station = teamNode.path("station").asString();
                                int points = station.startsWith("Red") ? scoreRed.get() : scoreBlue.get();
                                return Map.entry(teamNum, points);
                            });
                })
                .collect(Collectors.groupingBy(
                        Map.Entry::getKey,
                        Collectors.summingInt(Map.Entry::getValue)
                ));

        return sums.entrySet().stream()
                .map(e->new TeamScore(e.getKey(), e.getValue()))
                .toList();
    }

    private String response(String year, String args){
        String auth = user.concat(":").concat(token);

        Base64.Encoder enc = Base64.getEncoder();
        String encodedAuth = enc.encodeToString(auth.getBytes());

        RestClient rest = RestClient.create();

        return rest.get()
                .uri(baseUrl.concat("/")
                        .concat(year)
                        .concat(args))
                .header("Authorization", "Basic " + encodedAuth)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(String.class);
    }


    private List<Integer> parseTeamNumbers(String json) throws Exception {
        JsonNode root = MAPPER.readTree(json);
        JsonNode teamsNode = root.path("teams");

        if(!teamsNode.isArray()) return List.of();

        return StreamSupport.stream(teamsNode.spliterator(), false)
                .map(team->team.path("teamNumber").asInt())
                .toList();
    }

    private List<TeamOPR> constructOpr(List<Integer> teams, RealMatrix OPR){
        List<TeamOPR> oprs = new ArrayList<>();

        for (int i = 0; i < teams.size(); i++) {
            oprs.add(new TeamOPR(
                    teams.get(i), OPR.getEntry(i, 0)
            ));
        }

        return oprs;
    }
    private double[] sumVector(JsonNode matches, Map<Integer, Integer> teamToIndex, boolean hasPenalities){
        List<TeamScore> sum = calculateTotalScores(matches, hasPenalities);
        double[] vector = new double[teamToIndex.size()];
        sum.forEach(c->vector[teamToIndex.get(c.teamNumber())]=c.totalScore());
        return vector;
    }

    private Map<Integer, Integer> indexTeams(List<Integer> teams){
        AtomicInteger index = new AtomicInteger(0);
        return teams.stream()
                .collect(Collectors.toMap(
                        teamNumber -> teamNumber,
                        i -> index.getAndIncrement()
                ));
    }
    private double[][] constructAMatrix(JsonNode matches, Map<Integer, Integer> teamToIndex){
        int size = teamToIndex.size();
        double[][] aMatrix = new double[size][size];
        for(JsonNode match : matches){
            int redScore = match.path("scoreRedFinal").asInt();
            int blueScore = match.path("scoreBlueFinal").asInt();

            if (redScore == 0 && blueScore == 0) continue;

            List<Integer> redTeams = new ArrayList<>();
            List<Integer> blueTeams = new ArrayList<>();

            for(JsonNode team : match.path("teams")){
                int teamNum = team.path("teamNumber").asInt();
                String station = team.path("station").asString();

                if (station.startsWith("Red")) {
                    redTeams.add(teamNum);
                } else {
                    blueTeams.add(teamNum);
                }
            }

            incrementAlliance(aMatrix, redTeams, teamToIndex);
            incrementAlliance(aMatrix, blueTeams, teamToIndex);

        }

        return aMatrix;
    }
    private void incrementAlliance(double[][] matrix, List<Integer> teams, Map<Integer, Integer> map) {
        for (Integer i : teams) {
            for (Integer j : teams) {
                Integer row = map.get(i);
                Integer col = map.get(j);

                if (row != null && col != null) {
                    matrix[row][col]++;
                }
            }
        }
    }

}
