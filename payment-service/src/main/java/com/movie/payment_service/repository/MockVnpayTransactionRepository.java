package com.movie.payment_service.repository;

import com.movie.payment_service.entity.MockVnpayTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MockVnpayTransactionRepository extends JpaRepository<MockVnpayTransaction, String> {
}
