package com.trainreservation.service;

import com.trainreservation.entity.TrainStop;
import com.trainreservation.repository.TrainRepository;
import com.trainreservation.repository.TrainStopRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class TrainDataLoaderTest {

    @Autowired
    private TrainDataLoader trainDataLoader;

    @Autowired
    private TrainRepository trainRepository;

    @Autowired
    private TrainStopRepository trainStopRepository;

    @Test
    void loadsValidCsvRowsAtStartupAndSkipsDuplicatesOnRestart() throws Exception {
        assertThat(trainRepository.count()).isEqualTo(5);
        assertThat(trainStopRepository.count()).isEqualTo(25);

        List<TrainStop> stops = trainStopRepository.findByTrainTrainNumberOrderBySequenceAsc("12951");
        assertThat(stops).hasSize(5);
        assertThat(stops.get(0).getArrivalTime()).isNull();
        assertThat(stops.get(0).getDepartureTime()).isNotNull();
        assertThat(stops.get(4).getArrivalTime()).isNotNull();
        assertThat(stops.get(4).getDepartureTime()).isNull();

        // Simulate restart: running the loader again must add no duplicates
        trainDataLoader.run(null);

        assertThat(trainRepository.count()).isEqualTo(5);
        assertThat(trainStopRepository.count()).isEqualTo(25);
    }

    @Test
    void skipsInvalidTrainAndStopRows() throws Exception {
        long initialTrains = trainRepository.count();
        long initialStops = trainStopRepository.count();

        String trainsCsv = """
                train_number,train_name,source_code,source_name,destination_code,destination_name,running_days
                1295,Short Number,AAA,Alpha,BBB,Beta,1111111
                1295A,Non Digit,AAA,Alpha,BBB,Beta,1111111
                99999,Bad Running Days,AAA,Alpha,BBB,Beta,1111119
                88888,,AAA,Alpha,BBB,Beta,1111111
                77777,Valid Test Express,AAA,Alpha,BBB,Beta,1010101
                """;

        String stopsCsv = """
                train_number,sequence,station_code,station_name,arrival_time,departure_time,journey_day
                99999,1,AAA,Alpha,,10:00,1
                77777,0,AAA,Alpha,,10:00,1
                77777,1,AAA,Alpha,,,1
                77777,1,AAA,Alpha,,25:99,1
                77777,1,AAA,Alpha,,10:00,1
                77777,2,BBB,Beta,14:30,,1
                """;

        trainDataLoader.loadFromStreams(
                new ByteArrayInputStream(trainsCsv.getBytes(StandardCharsets.UTF_8)),
                new ByteArrayInputStream(stopsCsv.getBytes(StandardCharsets.UTF_8))
        );

        assertThat(trainRepository.count()).isEqualTo(initialTrains + 1);
        assertThat(trainRepository.findById("77777")).isPresent();
        assertThat(trainStopRepository.count()).isEqualTo(initialStops + 2);
        assertThat(trainStopRepository.findByTrainTrainNumberOrderBySequenceAsc("77777"))
                .extracting(TrainStop::getStationCode)
                .containsExactly("AAA", "BBB");
    }
}
