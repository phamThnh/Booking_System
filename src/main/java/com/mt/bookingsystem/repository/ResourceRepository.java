package com.mt.bookingsystem.repository;

import com.mt.bookingsystem.entity.Resource;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ResourceRepository extends JpaRepository<Resource, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Resource WHERE r.resourceId = :id")
    Optional<Resource> findByIdWithLock(@Param("resourceId") Long id);

    List<Resource> findByVenueId(Long venueId);
}
