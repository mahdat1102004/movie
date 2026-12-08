package com.movie.payment_service.repository;

import com.movie.payment_service.entity.Incident;
import com.movie.payment_service.entity.IncidentStatus;
import com.movie.payment_service.entity.IncidentType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface IncidentRepository extends JpaRepository<Incident, Long> {

    long countByStatus(IncidentStatus status);

    @Query("""
            select i from Incident i
            where i.status = com.movie.payment_service.entity.IncidentStatus.OPEN and i.type = :type
              and ((:txnRef is not null and i.txnRef = :txnRef) or (:txnRef is null and :bookingId is not null and i.bookingId = :bookingId))
            """)
    List<Incident> findOpen(@Param("type") IncidentType type, @Param("txnRef") String txnRef, @Param("bookingId") String bookingId);

    @Query("""
            select i from Incident i
            where i.status = com.movie.payment_service.entity.IncidentStatus.OPEN and i.type in :types
              and ((:txnRef is not null and i.txnRef = :txnRef) or (:bookingId is not null and i.bookingId = :bookingId))
            """)
    List<Incident> findOpenRelated(@Param("types") Collection<IncidentType> types, @Param("txnRef") String txnRef,
                                   @Param("bookingId") String bookingId);

    @Query("""
            select i from Incident i
            where (:status is null or i.status = :status)
              and (:type is null or i.type = :type)
              and (:keyword is null or i.bookingId like concat(:keyword, '%') or i.txnRef like concat('%', :keyword, '%')
                   or lower(i.userName) like lower(concat('%', :keyword, '%')))
            """)
    Page<Incident> search(@Param("status") IncidentStatus status, @Param("type") IncidentType type,
                          @Param("keyword") String keyword, Pageable pageable);
}
