package com.movie.payment_service.repository;

import com.movie.payment_service.entity.ReconcileRun;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReconcileRunRepository extends JpaRepository<ReconcileRun, Long> {
}
