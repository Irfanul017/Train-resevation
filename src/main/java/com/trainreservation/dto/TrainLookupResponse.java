package com.trainreservation.dto;

import java.util.List;

public record TrainLookupResponse(
        String trainNumber,
        String trainName,
        String runningDays,
        List<TrainStopResponse> stops
) {
}
