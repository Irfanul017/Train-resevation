package com.trainreservation.service;

import com.trainreservation.entity.Train;
import com.trainreservation.entity.TrainStop;
import com.trainreservation.repository.TrainRepository;
import com.trainreservation.repository.TrainStopRepository;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class TrainDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(TrainDataLoader.class);
    private static final Pattern TRAIN_NUMBER_PATTERN = Pattern.compile("^\\d{5}$");
    private static final Pattern RUNNING_DAYS_PATTERN = Pattern.compile("^[01]{7}$");
    private static final List<DateTimeFormatter> TIME_FORMATTERS = List.of(
            DateTimeFormatter.ofPattern("H:mm"),
            DateTimeFormatter.ofPattern("HH:mm:ss")
    );
    private static final CSVFormat CSV_FORMAT = CSVFormat.DEFAULT.builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .setIgnoreEmptyLines(true)
            .setTrim(true)
            .build();

    private final TrainRepository trainRepository;
    private final TrainStopRepository trainStopRepository;

    public TrainDataLoader(TrainRepository trainRepository, TrainStopRepository trainStopRepository) {
        this.trainRepository = trainRepository;
        this.trainStopRepository = trainStopRepository;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        ClassPathResource trainsResource = new ClassPathResource("trains.csv");
        ClassPathResource stopsResource = new ClassPathResource("stops.csv");
        if (!trainsResource.exists() || !stopsResource.exists()) {
            log.warn("trains.csv or stops.csv not found on classpath; skipping startup train data load");
            return;
        }
        try (InputStream trainsStream = trainsResource.getInputStream();
             InputStream stopsStream = stopsResource.getInputStream()) {
            loadFromStreams(trainsStream, stopsStream);
        }
    }

    public void loadFromStreams(InputStream trainsStream, InputStream stopsStream) throws IOException {
        int trainsAdded = loadTrains(trainsStream);
        int stopsAdded = loadStops(stopsStream);
        log.info("Train data load complete: {} trains added, {} stops added", trainsAdded, stopsAdded);
    }

    private int loadTrains(InputStream trainsStream) throws IOException {
        int added = 0;
        try (Reader reader = new InputStreamReader(trainsStream, StandardCharsets.UTF_8);
             CSVParser parser = CSV_FORMAT.parse(reader)) {
            for (CSVRecord record : parser) {
                Optional<Train> parsed = parseTrain(record);
                if (parsed.isEmpty()) {
                    continue;
                }
                Train train = parsed.get();
                if (trainRepository.existsById(train.getTrainNumber())) {
                    continue;
                }
                trainRepository.save(train);
                added++;
            }
        }
        return added;
    }

    private int loadStops(InputStream stopsStream) throws IOException {
        int added = 0;
        try (Reader reader = new InputStreamReader(stopsStream, StandardCharsets.UTF_8);
             CSVParser parser = CSV_FORMAT.parse(reader)) {
            for (CSVRecord record : parser) {
                Optional<TrainStop> parsed = parseStop(record);
                if (parsed.isEmpty()) {
                    continue;
                }
                TrainStop stop = parsed.get();
                String trainNumber = stop.getTrain().getTrainNumber();
                if (trainStopRepository.existsByTrainTrainNumberAndSequence(trainNumber, stop.getSequence())) {
                    continue;
                }
                trainStopRepository.save(stop);
                added++;
            }
        }
        return added;
    }

    private Optional<Train> parseTrain(CSVRecord record) {
        String trainNumber = getField(record, "train_number");
        String trainName = getField(record, "train_name");
        String sourceCode = getField(record, "source_code");
        String sourceName = getField(record, "source_name");
        String destinationCode = getField(record, "destination_code");
        String destinationName = getField(record, "destination_name");
        String runningDays = getField(record, "running_days");

        if (isBlank(trainNumber) || !TRAIN_NUMBER_PATTERN.matcher(trainNumber).matches()) {
            log.warn("Skipping trains.csv row {}: invalid train_number '{}'", record.getRecordNumber(), trainNumber);
            return Optional.empty();
        }
        if (isBlank(trainName) || isBlank(sourceCode) || isBlank(sourceName)
                || isBlank(destinationCode) || isBlank(destinationName)) {
            log.warn("Skipping trains.csv row {}: missing required text field(s)", record.getRecordNumber());
            return Optional.empty();
        }
        if (isBlank(runningDays) || !RUNNING_DAYS_PATTERN.matcher(runningDays).matches()) {
            log.warn("Skipping trains.csv row {}: invalid running_days '{}'", record.getRecordNumber(), runningDays);
            return Optional.empty();
        }
        return Optional.of(new Train(
                trainNumber, trainName, sourceCode, sourceName, destinationCode, destinationName, runningDays
        ));
    }

    private Optional<TrainStop> parseStop(CSVRecord record) {
        String trainNumber = getField(record, "train_number");
        String sequenceText = getField(record, "sequence");
        String stationCode = getField(record, "station_code");
        String stationName = getField(record, "station_name");
        String arrivalText = getField(record, "arrival_time");
        String departureText = getField(record, "departure_time");
        String journeyDayText = getField(record, "journey_day");

        if (isBlank(trainNumber) || !TRAIN_NUMBER_PATTERN.matcher(trainNumber).matches()) {
            log.warn("Skipping stops.csv row {}: invalid train_number '{}'", record.getRecordNumber(), trainNumber);
            return Optional.empty();
        }
        Optional<Train> train = trainRepository.findById(trainNumber);
        if (train.isEmpty()) {
            log.warn("Skipping stops.csv row {}: unknown train_number '{}'", record.getRecordNumber(), trainNumber);
            return Optional.empty();
        }

        Integer sequence = parsePositiveInt(sequenceText);
        Integer journeyDay = parsePositiveInt(journeyDayText);
        if (sequence == null || journeyDay == null) {
            log.warn("Skipping stops.csv row {}: invalid sequence '{}' or journey_day '{}'",
                    record.getRecordNumber(), sequenceText, journeyDayText);
            return Optional.empty();
        }
        if (isBlank(stationCode) || isBlank(stationName)) {
            log.warn("Skipping stops.csv row {}: missing station_code or station_name", record.getRecordNumber());
            return Optional.empty();
        }
        if (isBlank(arrivalText) && isBlank(departureText)) {
            log.warn("Skipping stops.csv row {}: both arrival_time and departure_time are empty",
                    record.getRecordNumber());
            return Optional.empty();
        }

        LocalTime arrivalTime = parseOptionalTime(arrivalText, record.getRecordNumber(), "arrival_time");
        if (!isBlank(arrivalText) && arrivalTime == null) {
            return Optional.empty();
        }
        LocalTime departureTime = parseOptionalTime(departureText, record.getRecordNumber(), "departure_time");
        if (!isBlank(departureText) && departureTime == null) {
            return Optional.empty();
        }

        return Optional.of(new TrainStop(
                train.get(), sequence, stationCode, stationName, arrivalTime, departureTime, journeyDay
        ));
    }

    private static String getField(CSVRecord record, String header) {
        return record.isMapped(header) ? record.get(header) : null;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static Integer parsePositiveInt(String text) {
        if (isBlank(text)) {
            return null;
        }
        try {
            int value = Integer.parseInt(text.trim());
            return value > 0 ? value : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static LocalTime parseOptionalTime(String text, long rowNumber, String fieldName) {
        if (isBlank(text)) {
            return null;
        }
        for (DateTimeFormatter formatter : TIME_FORMATTERS) {
            try {
                return LocalTime.parse(text.trim(), formatter);
            } catch (DateTimeParseException ignored) {
                // Try next supported format
            }
        }
        log.warn("Skipping stops.csv row {}: invalid {} '{}'", rowNumber, fieldName, text);
        return null;
    }
}
