package com.mailmind.backend.repository;

import com.mailmind.backend.entity.ConnectedEmailAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ConnectedEmailAccountRepository extends JpaRepository<ConnectedEmailAccount, Long> {

    List<ConnectedEmailAccount> findByOwnerIdOrderByConnectedAtDesc(Long ownerId);

    Optional<ConnectedEmailAccount> findByOwnerIdAndEmailAddressIgnoreCase(Long ownerId, String emailAddress);

    Optional<ConnectedEmailAccount> findFirstByOwnerIdAndStatusOrderByUpdatedAtDesc(Long ownerId, String status);

    void deleteByOwnerId(Long ownerId);
}
