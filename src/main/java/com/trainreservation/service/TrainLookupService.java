package com.trainreservation.service;

import com.trainreservation.dto.TrainLookupResponse;
import com.trainreservation.dto.TrainStopResponse;
import com.trainreservation.entity.Train;
import com.trainreservation.repository.TrainRepository;
import com.trainreservation.repository.TrainStopRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class TrainLookupService {

    private static final Pattern FIVE_DIGITS = Pattern.compile("^\\d{5}$");

    private final TrainRepository trainRepository;
    private final TrainStopRepository trainStopRepository;

    public TrainLookupService(TrainRepository trainRepository, TrainStopRepository trainStopRepository) {
        this.trainRepository = trainRepository;
        this.trainStopRepository = trainStopRepository;
    }

    @Transactional(readOnly = true)
    public Optional<TrainLookupResponse> findTrainByNumber(String trainNumber) {
        if (trainNumber == null || !FIVE_DIGITS.matcher(trainNumber).matches()) {
            return Optional.empty();
        }

        Optional<Train> trainOpt = trainRepository.findById(trainNumber);
        if (trainOpt.isEmpty()) {
            return Optional.empty();
        }

        Train train = trainOpt.get();
        List<TrainStopResponse> stops = trainStopRepository
                .findByTrainTrainNumberOrderBySequenceAsc(trainNumber)
                .stream()
                .map(stop -> new TrainStopResponse(
                        stop.getSequence(),
                        stop.getStationCode(),
                        stop.getStationName(),
                        stop.getArrivalTime(),
                        stop.getDepartureTime(),
                        stop.getJourneyDay()
                ))
                .toList();

        return Optional.of(new TrainLookupResponse(
                train.getTrainNumber(),
                train.getTrainName(),
                train.getRunningDays(),
                stops
        ));
    }
}
