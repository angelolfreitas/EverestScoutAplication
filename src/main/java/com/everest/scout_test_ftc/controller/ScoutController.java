package com.everest.scout_test_ftc.controller;

import com.everest.scout_test_ftc.entity.DTO.TeamOPR;
import com.everest.scout_test_ftc.entity.DTO.TeamScore;
import com.everest.scout_test_ftc.service.FIRSTAuthorizationService;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;
//fazer um link com o video no youtube
@Controller
@AllArgsConstructor
@RequestMapping("/scout")
public class ScoutController {
    private final FIRSTAuthorizationService service;

    @GetMapping("/{year}/{event}/{fouls}")
    public ResponseEntity<List<TeamOPR>> getOPRNoFouls(@PathVariable String year,
                                                        @PathVariable String event,
                                                       @PathVariable boolean fouls) throws Exception {
        return ResponseEntity.ok(service.calculateOPR(year, event, fouls));
    }
}
