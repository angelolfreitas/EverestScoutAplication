package com.everest.scout_test_ftc.controller;

import com.everest.scout_test_ftc.service.FIRSTAuthorizationService;
import lombok.AllArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http
        .ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;

@Controller
@AllArgsConstructor
@RequestMapping("/teams")
public class TeamsController {
    private final FIRSTAuthorizationService service;

    @GetMapping("/{year}/{event}")
    public ResponseEntity<List<Integer>> getTeamNumbers(@PathVariable String year,
                                          @PathVariable String event){
        return ResponseEntity.ok(service.teamNumbers(year, event));
    }
}
