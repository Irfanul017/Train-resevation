package com.trainreservation.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "reservations",
        uniqueConstraints = @UniqueConstraint(name = "uk_reservations_pnr", columnNames = "pnr")
)
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pnr", length = 10, nullable = false, unique = true)
    private String pnr;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "train_number", nullable = false)
    private Train train;

    @Column(name = "class_type", length = 10, nullable = false)
    private String classType;

    @Column(name = "journey_date", nullable = false)
    private LocalDate journeyDate;

    @Column(name = "source_code", length = 10, nullable = false)
    private String sourceCode;

    @Column(name = "destination_code", length = 10, nullable = false)
    private String destinationCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    private ReservationStatus status;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @OneToMany(mappedBy = "reservation", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Passenger> passengers = new ArrayList<>();

    protected Reservation() {
    }

    public Reservation(
            String pnr,
            User user,
            Train train,
            String classType,
            LocalDate journeyDate,
            String sourceCode,
            String destinationCode,
            ReservationStatus status,
            LocalDateTime createdAt
    ) {
        this.pnr = pnr;
        this.user = user;
        this.train = train;
        this.classType = classType;
        this.journeyDate = journeyDate;
        this.sourceCode = sourceCode;
        this.destinationCode = destinationCode;
        this.status = status;
        this.createdAt = createdAt;
    }

    public void addPassenger(Passenger passenger) {
        passengers.add(passenger);
        passenger.setReservation(this);
    }

    public void cancel(LocalDateTime cancelledAt) {
        this.status = ReservationStatus.CANCELLED;
        this.cancelledAt = cancelledAt;
    }

    public Long getId() {
        return id;
    }

    public String getPnr() {
        return pnr;
    }

    public User getUser() {
        return user;
    }

    public Train getTrain() {
        return train;
    }

    public String getClassType() {
        return classType;
    }

    public LocalDate getJourneyDate() {
        return journeyDate;
    }

    public String getSourceCode() {
        return sourceCode;
    }

    public String getDestinationCode() {
        return destinationCode;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }

    public List<Passenger> getPassengers() {
        return passengers;
    }
}
