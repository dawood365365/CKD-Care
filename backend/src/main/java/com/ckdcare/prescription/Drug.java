package com.ckdcare.prescription;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "drug")
@Getter
@NoArgsConstructor
public class Drug {

    public enum DrugClass { CINACALCET, CALCITRIOL, VITAMIN_D_ANALOG, CPB, NCPB, NUTRITIONAL_VITAMIN_D }

    @Id
    private Long id;

    @Column(nullable = false, unique = true)
    private String code;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "drug_class", nullable = false)
    private DrugClass drugClass;

    @Column(name = "default_unit", nullable = false)
    private String defaultUnit;

    /** Fraction of the salt weight that is elemental calcium (CPBs only). */
    @Column(name = "elemental_calcium_fraction")
    private Double elementalCalciumFraction;

    @Column(nullable = false)
    private boolean active;
}
