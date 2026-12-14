package com.movie.payment_service.repository;

import com.movie.payment_service.entity.Payment;
import com.movie.payment_service.entity.PaymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, String> {

    Optional<Payment> findByTxnRef(String txnRef);

    List<Payment> findByBookingIdOrderByCreatedAtDesc(String bookingId);

    List<Payment> findByStatusAndCreatedAtBefore(PaymentStatus status, LocalDateTime before);

    List<Payment> findByStatusAndBookingConfirmedAtIsNullAndPaidAtBefore(PaymentStatus status, LocalDateTime before);

    List<Payment> findByStatusAndRefundAttemptsLessThan(PaymentStatus status, int attempts);

    List<Payment> findByStatusAndRefundRequestedAtBefore(PaymentStatus status, LocalDateTime before);

    long countByStatusIn(Collection<PaymentStatus> statuses);

    @Query("""
            select p from Payment p
            where (:status is null or p.status = :status)
              and (:keyword is null or p.txnRef like concat('%', :keyword, '%')
                   or p.bookingId like concat(:keyword, '%')
                   or lower(p.userName) like lower(concat('%', :keyword, '%')))
            """)
    Page<Payment> search(@Param("status") PaymentStatus status, @Param("keyword") String keyword, Pageable pageable);
}
