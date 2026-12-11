package com.wiremit.transfer.repository;

import java.util.List;
import java.util.Optional;

import com.wiremit.transfer.entity.Transfer;
import com.wiremit.transfer.entity.TransferStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransferRepository extends JpaRepository<Transfer, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Transfer t where t.id = :id")
    Optional<Transfer> findByIdForUpdate(@Param("id") Long id);

    List<Transfer> findByCustomerIdOrderByCreatedAtDescIdDesc(Long customerId);

    List<Transfer> findByCustomerIdAndStatusOrderByCreatedAtDescIdDesc(
            Long customerId, TransferStatus status);
}
