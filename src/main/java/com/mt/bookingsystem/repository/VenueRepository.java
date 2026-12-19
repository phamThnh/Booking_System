package com.mt.bookingsystem.repository;

import com.mt.bookingsystem.entity.Venue;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VenueRepository extends JpaRepository<Venue,Long> {
    List<Venue> findByOwnerId(Long ownerId);
}
