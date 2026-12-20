package com.ckdcare.prescription;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PrescriptionRepository extends JpaRepository<Prescription, Long> {

    Optional<Prescription> findByVisitId(Long visitId);

    List<Prescription> findByVisitIdIn(Collection<Long> visitIds);

    /** The most recent approved prescription for a patient strictly before a visit date (current treatment). */
    @Query("""
            select p from Prescription p join p.visit v
            where v.patient.id = :patientId and v.archived = false
              and p.status = com.ckdcare.prescription.Prescription.Status.APPROVED
              and v.visitDate < :before
            order by v.visitDate desc limit 1""")
    Optional<Prescription> findLastApprovedBefore(@Param("patientId") Long patientId, @Param("before") LocalDate before);

    @Query("""
            select p from Prescription p join fetch p.visit v join fetch v.patient pt join fetch p.author
            where p.status in :statuses and v.archived = false and pt.archived = false
            order by p.updatedAt desc""")
    List<Prescription> findQueue(@Param("statuses") Collection<Prescription.Status> statuses);

    @Query("""
            select p from Prescription p join fetch p.visit v join fetch v.patient pt join fetch p.author
            where p.author.id = :authorId and p.status in :statuses and v.archived = false
            order by p.updatedAt desc""")
    List<Prescription> findByAuthorAndStatuses(@Param("authorId") Long authorId,
                                               @Param("statuses") Collection<Prescription.Status> statuses);

    long countByStatus(Prescription.Status status);
}
