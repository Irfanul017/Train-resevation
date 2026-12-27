package com.trainreservation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalTime;

@Entity
@Table(
        name = "train_stops",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_train_stops_train_sequence",
                columnNames = {"train_number", "sequence"}
        )
)
public class TrainStop {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "train_number", nullable = false)
    private Train train;

    @Column(name = "sequence", nullable = false)
    private Integer sequence;

    @Column(name = "station_code", length = 10, nullable = false)
    private String stationCode;

    @Column(name = "station_name", length = 150, nullable = false)
    private String stationName;

    @Column(name = "arrival_time")
    private LocalTime arrivalTime;

    @Column(name = "departure_time")
    private LocalTime departureTime;

    @Column(name = "journey_day", nullable = false)
    private Integer journeyDay;

    protected TrainStop() {
    }

    public TrainStop(
            Train train,
            Integer sequence,
            String stationCode,
            String stationName,
            LocalTime arrivalTime,
            LocalTime departureTime,
            Integer journeyDay
    ) {
        this.train = train;
        this.sequence = sequence;
        this.stationCode = stationCode;
        this.stationName = stationName;
        this.arrivalTime = arrivalTime;
        this.departureTime = departureTime;
        this.journeyDay = journeyDay;
    }

    public Long getId() {
        return id;
    }

    public Train getTrain() {
        return train;
    }

    public Integer getSequence() {
        return sequence;
    }

    public String getStationCode() {
        return stationCode;
    }

    public String getStationName() {
        return stationName;
    }

    public LocalTime getArrivalTime() {
        return arrivalTime;
    }

    public LocalTime getDepartureTime() {
        return departureTime;
    }

    public Integer getJourneyDay() {
        return journeyDay;
    }
}
