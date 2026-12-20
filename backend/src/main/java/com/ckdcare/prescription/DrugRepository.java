package com.ckdcare.prescription;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DrugRepository extends JpaRepository<Drug, Long> {

    List<Drug> findByActiveTrueOrderByDrugClassAscNameAsc();

    Optional<Drug> findByCode(String code);
}
