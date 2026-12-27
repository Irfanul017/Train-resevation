package com.trainreservation.dto;

import java.time.LocalTime;

public record TrainStopResponse(
        int sequence,
        String stationCode,
        String stationName,
        LocalTime arrivalTime,
        LocalTime departureTime,
        int journeyDay
) {
}
