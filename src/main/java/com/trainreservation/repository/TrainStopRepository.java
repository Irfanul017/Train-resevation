package com.trainreservation.repository;

import com.trainreservation.entity.TrainStop;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TrainStopRepository extends JpaRepository<TrainStop, Long> {

    List<TrainStop> findByTrainTrainNumberOrderBySequenceAsc(String trainNumber);

    boolean existsByTrainTrainNumberAndSequence(String trainNumber, Integer sequence);
}
