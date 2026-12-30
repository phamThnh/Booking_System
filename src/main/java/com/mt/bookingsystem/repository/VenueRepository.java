package com.mt.bookingsystem.repository;

import com.mt.bookingsystem.entity.Venue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface VenueRepository extends JpaRepository<Venue, Long> {

    @Query("SELECT v FROM Venue v WHERE v.user.userId = :ownerId")
    List<Venue> findByOwnerId(@Param("ownerId") Long ownerId);

    List<Venue> findAllByOrderByVenueIdAsc();

    @Query("SELECT v FROM Venue v JOIN FETCH v.user ORDER BY v.venueId ASC")
    List<Venue> findAllWithUserOrderByVenueIdAsc();
}
