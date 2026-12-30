package com.mt.bookingsystem.repository;

import com.mt.bookingsystem.entity.Resource;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ResourceRepository extends JpaRepository<Resource, Long> {

    //khóa bi quan ngăn đặt trùng lịch
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Resource r WHERE r.resourceId = :id")
    Optional<Resource> findByIdWithLock(@Param("id") Long id);

    @Query("SELECT r FROM Resource r JOIN FETCH r.venue WHERE r.resourceId = :id")
    Optional<Resource> findByIdWithVenue(@Param("id") Long id);

    @Query("SELECT r FROM Resource r WHERE r.venue.venueId = :venueId ORDER BY r.resourceId ASC")
    List<Resource> findByVenueId(@Param("venueId") Long venueId);
}
