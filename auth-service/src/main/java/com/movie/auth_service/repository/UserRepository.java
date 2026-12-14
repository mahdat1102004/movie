package com.movie.auth_service.repository;

import com.movie.auth_service.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, String> {
    Optional<User> findByUserName(String username);
    Optional<User> findByEmail(String email);
    boolean existsByUserName(String userName);
    boolean existsByEmail(String email);

    boolean existsByPhone(String phone);

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByUserNameIgnoreCase(String userName);

    boolean existsByEmailIgnoreCase(String email);

    @Query("select u.createdAt from User u where u.role = 'USER' and u.createdAt >= :from")
    List<LocalDateTime> findCustomerCreatedAtSince(@Param("from") LocalDateTime from);

    @Query("select count(u) from User u where u.role = 'USER'")
    long countCustomers();
}
