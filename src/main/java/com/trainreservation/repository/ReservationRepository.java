package com.trainreservation.repository;

import com.trainreservation.entity.Reservation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    boolean existsByPnr(String pnr);

    Optional<Reservation> findByPnrAndUserId(String pnr, Long userId);

    @EntityGraph(attributePaths = {"train", "passengers"})
    Optional<Reservation> findWithDetailsByPnrAndUserId(String pnr, Long userId);

    @EntityGraph(attributePaths = {"train"})
    List<Reservation> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);
}
