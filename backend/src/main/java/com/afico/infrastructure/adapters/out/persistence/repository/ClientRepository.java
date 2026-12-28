package com.afico.infrastructure.adapters.out.persistence.repository;

import com.afico.infrastructure.adapters.out.persistence.entity.Client;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ClientRepository extends JpaRepository<Client, Long>, JpaSpecificationExecutor<Client> {

    Optional<Client> findByClientCode(String clientCode);

    Optional<Client> findByEmail(String email);
    
    Optional<Client> findByPhone(String phone);

    Optional<Client> findByMagicLinkToken(UUID magicLinkToken);

    boolean existsByPhone(String phone);

    @org.springframework.data.jpa.repository.Query(value = "select nextval('client_code_seq')", nativeQuery = true)
    long nextClientNumber();

    long countByCreatedAtGreaterThanEqual(java.time.LocalDateTime since);


    List<Client> findByStatus(String status);
    
    long countByStatus(String status);

    @Query("SELECT c FROM Client c WHERE c.status = 'ACTIVE' ORDER BY c.fullName")
    List<Client> findAllActiveClients();

    @Query("SELECT c FROM Client c WHERE " +
           "LOWER(c.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(c.email) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(c.phone) LIKE LOWER(CONCAT('%', :search, '%'))")
    List<Client> searchClients(@Param("search") String search);

    boolean existsByClientCode(String clientCode);

    boolean existsByEmail(String email);

    @Query("SELECT COUNT(c) FROM Client c WHERE c.status = 'ACTIVE'")
    long countActiveClients();
}
