package com.trainreservation.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class BookingRequest {

    @NotBlank(message = "Train number is required")
    @Pattern(regexp = "^\\d{5}$", message = "Train number must be 5 digits")
    private String trainNumber;

    @NotBlank(message = "Class is required")
    @Pattern(regexp = "^(SL|3A|2A|1A|CC)$", message = "Class must be SL, 3A, 2A, 1A or CC")
    private String classType;

    @NotNull(message = "Journey date is required")
    private LocalDate journeyDate;

    @NotBlank(message = "Source station is required")
    private String sourceCode;

    @NotBlank(message = "Destination station is required")
    private String destinationCode;

    @NotNull(message = "At least 1 passenger is required")
    @Size(min = 1, max = 4, message = "Booking must have between 1 and 4 passengers")
    @Valid
    private List<PassengerRequest> passengers = new ArrayList<>();

    public String getTrainNumber() {
        return trainNumber;
    }

    public void setTrainNumber(String trainNumber) {
        this.trainNumber = trainNumber;
    }

    public String getClassType() {
        return classType;
    }

    public void setClassType(String classType) {
        this.classType = classType;
    }

    public LocalDate getJourneyDate() {
        return journeyDate;
    }

    public void setJourneyDate(LocalDate journeyDate) {
        this.journeyDate = journeyDate;
    }

    public String getSourceCode() {
        return sourceCode;
    }

    public void setSourceCode(String sourceCode) {
        this.sourceCode = sourceCode;
    }

    public String getDestinationCode() {
        return destinationCode;
    }

    public void setDestinationCode(String destinationCode) {
        this.destinationCode = destinationCode;
    }

    public List<PassengerRequest> getPassengers() {
        return passengers;
    }

    public void setPassengers(List<PassengerRequest> passengers) {
        this.passengers = passengers;
    }
}
