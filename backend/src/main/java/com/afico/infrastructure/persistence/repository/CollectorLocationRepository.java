package com.afico.infrastructure.persistence.repository;

import com.afico.infrastructure.persistence.entity.CollectorLocationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CollectorLocationRepository extends JpaRepository<CollectorLocationEntity, UUID> {
    
    /**
     * Obtener última ubicación del cobrador
     */
    Optional<CollectorLocationEntity> findTopByCollectorIdOrderByTimestampDesc(UUID collectorId);
    
    /**
     * Obtener ubicaciones del cobrador en un rango de tiempo
     */
    List<CollectorLocationEntity> findByCollectorIdAndTimestampBetween(
        UUID collectorId, 
        LocalDateTime start, 
        LocalDateTime end
    );
    
    /**
     * Obtener últimas ubicaciones de todos los cobradores
     */
    @Query("SELECT cl FROM CollectorLocationEntity cl WHERE cl.timestamp = " +
           "(SELECT MAX(cl2.timestamp) FROM CollectorLocationEntity cl2 WHERE cl2.collectorId = cl.collectorId)")
    List<CollectorLocationEntity> findLatestLocationsForAllCollectors();
}
