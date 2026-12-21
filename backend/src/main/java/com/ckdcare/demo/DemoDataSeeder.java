package com.ckdcare.demo;

import com.ckdcare.clinical.ClinicalEnums.EchoResult;
import com.ckdcare.clinical.ClinicalEnums.TreatmentAction;
import com.ckdcare.clinical.LabMath;
import com.ckdcare.clinical.PthClassifier;
import com.ckdcare.clinical.RecommendationEngine;
import com.ckdcare.patient.Patient;
import com.ckdcare.patient.PatientRepository;
import com.ckdcare.prescription.Drug;
import com.ckdcare.prescription.DrugRepository;
import com.ckdcare.prescription.Prescription;
import com.ckdcare.prescription.PrescriptionItem;
import com.ckdcare.prescription.PrescriptionRecommendation;
import com.ckdcare.prescription.PrescriptionRepository;
import com.ckdcare.user.AppUser;
import com.ckdcare.user.AppUserRepository;
import com.ckdcare.visit.ReviewService;
import com.ckdcare.visit.Visit;
import com.ckdcare.visit.VisitRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Random;

/**
 * Rich SYNTHETIC demo data (enabled with CKD_DEMO_DATA=true, only on an empty database).
 * All names and MRNs are fictional. Each patient's history is generated visit by visit and the
 * prescriptions follow the real rule engine, so trends, similar cases and the approval queue are
 * populated realistically.
 */
@Component
@Order(2)
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private static final String[][] PATIENTS = {
            {"Ayesha Siddiqui", "F", "54"}, {"Imran Haider", "M", "61"}, {"Nadia Farooq", "F", "47"},
            {"Usman Tariq", "M", "68"}, {"Sana Javed", "F", "39"}, {"Kamran Aslam", "M", "72"},
            {"Rabia Noor", "F", "58"}, {"Faisal Mehmood", "M", "45"}, {"Hina Shah", "F", "63"},
            {"Zubair Khan", "M", "51"}, {"Maryam Iqbal", "F", "66"}, {"Adeel Raza", "M", "57"},
            {"Saima Yousaf", "F", "49"}, {"Tahir Abbas", "M", "70"}, {"Lubna Saeed", "F", "60"}};

    private final boolean enabled;
    private final String demoPassword;
    private final AppUserRepository users;
    private final PatientRepository patients;
    private final VisitRepository visits;
    private final PrescriptionRepository prescriptions;
    private final DrugRepository drugs;
    private final ReviewService reviews;
    private final PasswordEncoder passwordEncoder;
    private final TransactionTemplate tx;

    public DemoDataSeeder(@Value("${ckd.demo.enabled:false}") boolean enabled,
                          @Value("${ckd.demo.password:Demo@12345}") String demoPassword,
                          AppUserRepository users, PatientRepository patients, VisitRepository visits,
                          PrescriptionRepository prescriptions, DrugRepository drugs, ReviewService reviews,
                          PasswordEncoder passwordEncoder, TransactionTemplate tx) {
        this.enabled = enabled;
        this.demoPassword = demoPassword;
        this.users = users;
        this.patients = patients;
        this.visits = visits;
        this.prescriptions = prescriptions;
        this.drugs = drugs;
        this.reviews = reviews;
        this.passwordEncoder = passwordEncoder;
        this.tx = tx;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled || patients.count() > 0) {
            return;
        }
        log.info("Seeding synthetic demo data (password for demo accounts: CKD_DEMO_PASSWORD)");
        AppUser admin = tx.execute(s -> user("admin", "Demo Administrator", AppUser.Role.ADMIN, AppUser.Status.APPROVED));
        AppUser attending = tx.execute(s -> user("attending", "Dr. Demo Attending", AppUser.Role.ATTENDING, AppUser.Status.APPROVED));
        AppUser junior = tx.execute(s -> user("junior", "Dr. Demo Junior", AppUser.Role.JUNIOR, AppUser.Status.APPROVED));
        tx.executeWithoutResult(s -> user("new.junior", "Dr. Pending Request", AppUser.Role.JUNIOR, AppUser.Status.PENDING));

        Random rnd = new Random(2026);
        for (int i = 0; i < PATIENTS.length; i++) {
            int idx = i;
            tx.executeWithoutResult(s -> seedPatient(idx, rnd, junior, attending));
        }
        log.info("Demo data ready: {} patients, admin user '{}'", PATIENTS.length, admin == null ? "?" : admin.getUsername());
    }

    private AppUser user(String username, String name, AppUser.Role role, AppUser.Status status) {
        return users.findByUsernameIgnoreCase(username).orElseGet(() -> {
            AppUser u = new AppUser();
            u.setUsername(username);
            u.setFullName(name);
            u.setEmail(username + "@ckdcare.example");
            u.setRole(role);
            u.setStatus(status);
            u.setPasswordHash(passwordEncoder.encode(demoPassword));
            return users.save(u);
        });
    }

    /** Mutable medication state of one synthetic patient. */
    private static final class Regimen {
        double cinacalcet;   // mg/day
        double calcitriol;   // µg/day
        double paricalcitol; // µg, three times weekly
        double carbonate;    // mg/day calcium carbonate
        double sevelamer;    // mg/day
        double dialysate = 1.25;
    }

    private void seedPatient(int idx, Random rnd, AppUser junior, AppUser attending) {
        String[] info = PATIENTS[idx];
        Patient p = new Patient();
        p.setMrn("MRN-%04d".formatted(1001 + idx));
        p.setFullName(info[0]);
        p.setSex("F".equals(info[1]) ? Patient.Sex.FEMALE : Patient.Sex.MALE);
        p.setAge(Integer.parseInt(info[2]));
        p.setCreatedBy(junior);
        p.setCreatedAt(Instant.now().minusSeconds(86400L * 300));
        patients.save(p);

        boolean calcified = idx % 3 != 2;
        double lar = calcified ? 6 + rnd.nextInt(10) : rnd.nextInt(5);
        EchoResult echo = calcified && rnd.nextBoolean() ? EchoResult.POSITIVE : EchoResult.NEGATIVE;
        double pth = 60 + rnd.nextInt(800);
        double ca = 8.0 + rnd.nextDouble() * 2.2;
        double phos = 3.0 + rnd.nextDouble() * 3.5;
        int visitCount = 3 + rnd.nextInt(4);
        LocalDate last = LocalDate.now().minusDays(idx % 9);
        LocalDate first = last.minusDays(45L * (visitCount - 1));
        Regimen reg = new Regimen();

        for (int k = 0; k < visitCount; k++) {
            LocalDate date = first.plusDays(45L * k);
            pth = clamp(pth * (0.7 + rnd.nextDouble() * 0.7), 40, 1800);
            ca = clamp(ca + (rnd.nextDouble() - 0.5) * 1.2, 7.0, 11.2);
            phos = clamp(phos + (rnd.nextDouble() - 0.5) * 1.6, 2.6, 8.0);
            Double albumin = rnd.nextInt(5) == 0 ? null : round(3.0 + rnd.nextDouble() * 1.4, 1);

            Visit v = new Visit();
            v.setPatient(p);
            v.setVisitDate(date);
            v.setPth(round(pth, 0));
            v.setPthMeasuredOn(date);
            v.setCalcium(round(ca, 1));
            v.setAlbumin(albumin);
            v.setPhosphate(round(phos, 1));
            v.setChemistryMeasuredOn(date);
            v.setCorrectedCalcium(LabMath.correctedCalcium(v.getCalcium(), albumin));
            v.setVitaminD25(rnd.nextInt(3) == 0 ? null : round(12 + rnd.nextDouble() * 35, 0));
            v.setLarScore(lar);
            v.setLarMeasuredOn(first);
            v.setEchoResult(echo);
            v.setEchoMeasuredOn(first);
            v.setPatientGroup(LabMath.assignGroup(lar, echo).group());
            Double previousPth = k == 0 ? null : visits.findHistory(p.getId()).getLast().getPth();
            v.setPthSection(PthClassifier.classify(v.getPatientGroup(), v.getPth(), previousPth).section());
            v.setCreatedBy(junior);
            v.setCreatedAt(date.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().plusSeconds(3600L * 10));
            visits.saveAndFlush(v);

            boolean lastVisit = k == visitCount - 1;
            if (lastVisit && idx % 4 == 1) {
                continue; // latest results entered, no decision yet
            }
            RecommendationEngine.Result rec = reviews.recommend(v, null);
            apply(reg, rec);
            Prescription.Status status = lastVisit && idx % 4 == 0 ? Prescription.Status.SUBMITTED : Prescription.Status.APPROVED;
            savePrescription(v, reg, rec, status, junior, attending);
        }
    }

    private void apply(Regimen r, RecommendationEngine.Result rec) {
        for (RecommendationEngine.Item item : rec.items()) {
            if (!item.applicable()) {
                continue;
            }
            TreatmentAction a = item.action();
            switch (item.target()) {
                case CINACALCET -> r.cinacalcet = step(r.cinacalcet, a, 30, 30, 180);
                case CALCITRIOL -> r.calcitriol = step(r.calcitriol, a, 0.25, 0.25, 2.0);
                case VITAMIN_D_ANALOG -> r.paricalcitol = a == TreatmentAction.SWITCH_TO_CALCITRIOL ? 0 : step(r.paricalcitol, a, 2, 1, 10);
                case CPB -> r.carbonate = step(r.carbonate, a, 1500, 500, 4500);
                case NCPB -> r.sevelamer = step(r.sevelamer, a, 2400, 800, 7200);
                case DIALYSATE_CALCIUM -> r.dialysate = a == TreatmentAction.INCREASE_BY_0_25 ? Math.min(1.75, r.dialysate + 0.25)
                        : a == TreatmentAction.REDUCE_BY_0_25 ? Math.max(1.25, r.dialysate - 0.25) : r.dialysate;
            }
        }
    }

    private static double step(double current, TreatmentAction a, double start, double inc, double max) {
        return switch (a) {
            case START_OR_INCREASE -> current == 0 ? start : Math.min(max, current + inc);
            case DECREASE -> Math.max(0, current - inc);
            case STOP -> 0;
            default -> current;
        };
    }

    private void savePrescription(Visit v, Regimen r, RecommendationEngine.Result rec, Prescription.Status status,
                                  AppUser author, AppUser approver) {
        Prescription p = new Prescription();
        p.setVisit(v);
        p.setAuthor(author);
        p.setStatus(status);
        p.setDialysateCalcium(r.dialysate);
        p.setClinicianNote("Synthetic demo record (rule %s).".formatted(rec.ruleId()));
        Instant decided = v.getCreatedAt().plusSeconds(7200);
        p.setCreatedAt(decided);
        p.setUpdatedAt(decided);
        p.setSubmittedAt(decided);
        if (status == Prescription.Status.APPROVED) {
            p.setApprover(approver);
            p.setApprovedAt(decided.plusSeconds(3600));
        }
        addItem(p, "CINACALCET", r.cinacalcet, PrescriptionItem.Frequency.ONCE_DAILY);
        addItem(p, "CALCITRIOL", r.calcitriol, PrescriptionItem.Frequency.ONCE_DAILY);
        addItem(p, "PARICALCITOL", r.paricalcitol, PrescriptionItem.Frequency.THREE_TIMES_WEEKLY);
        addItem(p, "CALCIUM_CARBONATE", r.carbonate / 3, PrescriptionItem.Frequency.THREE_TIMES_DAILY);
        addItem(p, "SEVELAMER", r.sevelamer / 3, PrescriptionItem.Frequency.THREE_TIMES_DAILY);
        for (RecommendationEngine.Item item : rec.items()) {
            PrescriptionRecommendation pr = new PrescriptionRecommendation();
            pr.setPrescription(p);
            pr.setTarget(item.target());
            pr.setAction(item.action());
            pr.setApplicable(item.applicable());
            pr.setNote(item.note());
            p.getRecommendations().add(pr);
        }
        prescriptions.saveAndFlush(p);
    }

    private void addItem(Prescription p, String code, double dose, PrescriptionItem.Frequency f) {
        if (dose <= 0) {
            return;
        }
        Drug drug = drugs.findByCode(code).orElseThrow();
        PrescriptionItem i = new PrescriptionItem();
        i.setPrescription(p);
        i.setDrug(drug);
        i.setDose(round(dose, 2));
        i.setUnit(drug.getDefaultUnit());
        i.setFrequency(f);
        i.setDailyEquivalent(round(dose * f.perDay(), 2));
        p.getItems().add(i);
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static double round(double v, int places) {
        double f = Math.pow(10, places);
        return Math.round(v * f) / f;
    }
}
