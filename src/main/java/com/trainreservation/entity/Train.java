package com.trainreservation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "trains")
public class Train {

    @Id
    @Column(name = "train_number", length = 10, nullable = false)
    private String trainNumber;

    @Column(name = "train_name", length = 150, nullable = false)
    private String trainName;

    @Column(name = "source_code", length = 10, nullable = false)
    private String sourceCode;

    @Column(name = "source_name", length = 150, nullable = false)
    private String sourceName;

    @Column(name = "destination_code", length = 10, nullable = false)
    private String destinationCode;

    @Column(name = "destination_name", length = 150, nullable = false)
    private String destinationName;

    @Column(name = "running_days", length = 7, nullable = false)
    private String runningDays;

    protected Train() {
    }

    public Train(
            String trainNumber,
            String trainName,
            String sourceCode,
            String sourceName,
            String destinationCode,
            String destinationName,
            String runningDays
    ) {
        this.trainNumber = trainNumber;
        this.trainName = trainName;
        this.sourceCode = sourceCode;
        this.sourceName = sourceName;
        this.destinationCode = destinationCode;
        this.destinationName = destinationName;
        this.runningDays = runningDays;
    }

    public String getTrainNumber() {
        return trainNumber;
    }

    public String getTrainName() {
        return trainName;
    }

    public String getSourceCode() {
        return sourceCode;
    }

    public String getSourceName() {
        return sourceName;
    }

    public String getDestinationCode() {
        return destinationCode;
    }

    public String getDestinationName() {
        return destinationName;
    }

    public String getRunningDays() {
        return runningDays;
    }
}
