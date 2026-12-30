package com.mt.bookingsystem.repository;

import com.mt.bookingsystem.entity.Booking;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {
    @Query("""
    SELECT COUNT(b) > 0 FROM Booking b
        WHERE b.resource.resourceId = :resourceId
            AND b.status IN :status
            AND b.startTime < :endTime
            AND b.endTime > :startTime
                """)
    boolean existsOverlappingBooking(@Param("resourceId") Long resourceId,
                                     @Param("startTime") LocalDateTime start,
                                     @Param("endTime") LocalDateTime end,
                                     @Param("status") List<Booking.BookingStatus> statuses);

    @EntityGraph(attributePaths = {"resource"})
    @Query("""
    SELECT b FROM Booking b
        WHERE b.resource.resourceId = :id
            AND b.startTime >= :startTime
            AND b.startTime < :endTime
            AND b.status IN :status
        ORDER BY b.startTime ASC""")
    List<Booking> findByResourceIdAndStartTimeBetweenAndStatusIn(@Param("id") Long resourceId,
                                                                 @Param("startTime") LocalDateTime startOfDay,
                                                                 @Param("endTime") LocalDateTime endOfDayExclusive,
                                                                 @Param("status") List<Booking.BookingStatus> statuses);

    @EntityGraph(attributePaths = {"user", "resource", "resource.venue"})
    List<Booking> findByStatusAndCreateAtBefore(Booking.BookingStatus status, LocalDateTime cutoffTime);

    @EntityGraph(attributePaths = {"resource"})
    List<Booking> findByUser_UserIdOrderByCreateAtDesc(Long userId);
}
