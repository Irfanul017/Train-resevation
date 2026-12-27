package com.trainreservation.controller;

import com.trainreservation.dto.TrainLookupResponse;
import com.trainreservation.service.TrainLookupService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/trains")
public class TrainApiController {

    private final TrainLookupService trainLookupService;

    public TrainApiController(TrainLookupService trainLookupService) {
        this.trainLookupService = trainLookupService;
    }

    @GetMapping("/{trainNumber}")
    public ResponseEntity<TrainLookupResponse> getTrain(@PathVariable String trainNumber) {
        return trainLookupService.findTrainByNumber(trainNumber)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
