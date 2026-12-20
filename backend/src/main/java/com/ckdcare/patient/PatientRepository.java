package com.ckdcare.patient;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PatientRepository extends JpaRepository<Patient, Long> {

    @Query("select p from Patient p where lower(p.mrn) = lower(:mrn)")
    Optional<Patient> findByMrn(@Param("mrn") String mrn);

    @Query("""
            select p from Patient p
            where p.archived = false
              and (lower(p.mrn) = lower(:q) or lower(p.fullName) like lower(concat('%', :q, '%')))
            order by p.fullName""")
    List<Patient> search(@Param("q") String query, Pageable page);

    List<Patient> findByArchivedFalseOrderByFullNameAsc(Pageable page);

    long countByArchivedFalse();

    @Query("select p.mrn from Patient p")
    List<String> findAllMrns();

    @Query("select p.fullName from Patient p")
    List<String> findAllNames();
}
