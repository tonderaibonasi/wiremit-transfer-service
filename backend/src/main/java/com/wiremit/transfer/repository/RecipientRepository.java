package com.wiremit.transfer.repository;

import com.wiremit.transfer.entity.Recipient;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecipientRepository extends JpaRepository<Recipient, Long> {

    boolean existsByIdAndCustomerId(Long id, Long customerId);
}
