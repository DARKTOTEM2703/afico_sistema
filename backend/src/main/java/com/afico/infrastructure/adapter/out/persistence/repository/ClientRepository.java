package com.afico.infrastructure.adapter.out.persistence.repository;

import com.afico.infrastructure.adapter.out.persistence.entity.Client;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ClientRepository extends JpaRepository<Client, Long>, JpaSpecificationExecutor<Client> {

    Optional<Client> findByEmail(String email);

    Optional<Client> findByPhone(String phone);

    Optional<Client> findByMagicLinkToken(String magicLinkToken);

    boolean existsByPhoneIn(java.util.Collection<String> phones);

    @org.springframework.data.jpa.repository.Query(value = "select nextval('client_code_seq')", nativeQuery = true)
    long nextClientNumber();

    List<Client> findByStatus(String status);

    boolean existsByEmail(String email);
}
