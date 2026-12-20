package com.ckdcare.visit;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface VisitRepository extends JpaRepository<Visit, Long> {

    @Query("select v from Visit v where v.patient.id = :patientId and v.archived = false order by v.visitDate asc")
    List<Visit> findHistory(@Param("patientId") Long patientId);

    @Query("""
            select v from Visit v
            where v.patient.id = :patientId and v.archived = false and v.visitDate < :before
            order by v.visitDate desc limit 1""")
    Optional<Visit> findPreviousVisit(@Param("patientId") Long patientId, @Param("before") LocalDate before);

    @Query("""
            select v from Visit v
            where v.patient.id = :patientId and v.archived = false and v.pthMeasuredOn < :measuredOn
            order by v.pthMeasuredOn desc, v.visitDate desc limit 1""")
    Optional<Visit> findPreviousPthMeasurement(@Param("patientId") Long patientId, @Param("measuredOn") LocalDate measuredOn);

    @Query("""
            select v from Visit v
            where v.patient.id = :patientId and v.archived = false and v.visitDate <= :until
            order by v.visitDate desc limit 1""")
    Optional<Visit> findLatestOnOrBefore(@Param("patientId") Long patientId, @Param("until") LocalDate until);

    boolean existsByPatientIdAndVisitDateAndArchivedFalse(Long patientId, LocalDate visitDate);

    /** Candidate visits for similar-case search: every active visit of every other active patient. */
    @Query("""
            select v from Visit v join fetch v.patient p
            where v.archived = false and p.archived = false and p.id <> :patientId""")
    List<Visit> findSimilarityCandidates(@Param("patientId") Long patientId);

    long countByArchivedFalseAndVisitDateGreaterThanEqual(LocalDate since);
}
