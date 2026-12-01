package ca.vinaitsolution.telesoin.domain.usager;

import static ca.vinaitsolution.telesoin.domain.usager.RefusRsipa.attendu;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Évaluation du RSIPA versée au dossier, avec sa provenance (addenda 1, Q13; ADR-0177)")
class EvaluationRsipaTest {

    private static final LocalDate JOUR = LocalDate.of(2026, 11, 3);
    private static final Instant LE = Instant.parse("2026-12-01T15:00:00Z");
    private static final ContenuDEvaluationRsipa CONTENU = new ContenuDEvaluationRsipa(JOUR, new ProfilIsoSmaf(7),
            Optional.of(new ScoreSmaf(new BigDecimal("-38.5"))), new ContenuDEvaluationRsipa.Precisions(
            Optional.of(" Réévaluation "), Optional.of(" "), null));
    private static final EvaluationRsipa.Origine ORIGINE = new EvaluationRsipa.Origine("export.csv", "abc", 2, 0);

    @Test
    @DisplayName("une évaluation versée garde son contenu et dit d'où elle vient")
    void provenance() {
        EvaluationRsipa evaluation = new EvaluationRsipa(UUID.randomUUID(), new IdentifiantUsager(UUID.randomUUID()),
                new IdentifiantEtablissement("SQ-GIM"), CONTENU, new EvaluationRsipa.Provenance(ORIGINE, "e", "agent",
                LE));

        assertThat(evaluation.contenu().precisions().type()).contains("Réévaluation");
        assertThat(evaluation.contenu().precisions().numero()).as("un blanc vaut aucun").isEmpty();
        assertThat(evaluation.contenu().precisions().sommaire()).isEmpty();
        assertThat(evaluation.provenance().origine().versionDuFormat()).isZero();
        assertThat(EvaluationRsipa.SOURCE).isEqualTo("RSIPA");
        assertThat(evaluation.provenance().avecEmpreinte("f").empreinte()).isEqualTo("f");
    }

    @Test
    @DisplayName("le contenu porte son jour et son profil; ses précisions tiennent sans formule")
    void contenu() {
        ContenuDEvaluationRsipa sansPlus = new ContenuDEvaluationRsipa(JOUR, new ProfilIsoSmaf(1), null, null);

        assertThat(sansPlus.score()).isEmpty();
        assertThat(sansPlus.precisions()).isEqualTo(ContenuDEvaluationRsipa.Precisions.aucune());
        attendu(() -> new ContenuDEvaluationRsipa(null, new ProfilIsoSmaf(1), null, null),
                "evaluation-rsipa-datee-et-profilee");
        attendu(() -> new ContenuDEvaluationRsipa(JOUR, null, null, null), "evaluation-rsipa-datee-et-profilee");
        attendu(() -> new ContenuDEvaluationRsipa.Precisions(Optional.of("=1+1"), null, null),
                "precision-rsipa-inadmissible");
        attendu(() -> new ContenuDEvaluationRsipa.Precisions(null, Optional.of("x".repeat(41)), null),
                "precision-rsipa-inadmissible");
        attendu(() -> new ContenuDEvaluationRsipa.Precisions(null, null, Optional.of("a\u0007b")),
                "precision-rsipa-inadmissible");
    }

    @Test
    @DisplayName("l'empreinte reconnaît l'évaluation sans son nom, et change avec son contenu")
    void empreinte() {
        NumeroAssuranceMaladie nam = new NumeroAssuranceMaladie("TREL48031201");
        EvaluationRsipaLue avecNom = new EvaluationRsipaLue(new EvaluationRsipaLue.Identification(Optional.of(nam),
                null, Optional.of("Tremblay")), CONTENU);
        EvaluationRsipaLue sansNom = new EvaluationRsipaLue(new EvaluationRsipaLue.Identification(Optional.of(nam),
                Optional.empty(), null), CONTENU);
        EvaluationRsipaLue autreProfil = new EvaluationRsipaLue(sansNom.identification(),
                new ContenuDEvaluationRsipa(JOUR, new ProfilIsoSmaf(8), Optional.empty(), null));

        assertThat(avecNom.empreinte()).isEqualTo(sansNom.empreinte()).hasSize(64).isNotEqualTo(autreProfil.empreinte());
        attendu(() -> new EvaluationRsipaLue.Identification(null, null, Optional.of("Tremblay")),
                "evaluation-rsipa-identifiant-fiable");
        attendu(() -> new EvaluationRsipaLue(null, CONTENU), "evaluation-rsipa-lue-complete");
        attendu(() -> new EvaluationRsipaLue(sansNom.identification(), null), "evaluation-rsipa-lue-complete");
    }

    @Test
    @DisplayName("provenance, origine et évaluation incomplètes sont refusées")
    void incompletes() {
        EvaluationRsipa.Provenance provenance = new EvaluationRsipa.Provenance(ORIGINE, "e", "agent", LE);
        attendu(() -> new EvaluationRsipa.Provenance(null, "e", "agent", LE), "provenance-rsipa-complete");
        attendu(() -> new EvaluationRsipa.Provenance(ORIGINE, null, "agent", LE), "provenance-rsipa-complete");
        attendu(() -> new EvaluationRsipa.Provenance(ORIGINE, " ", "agent", LE), "provenance-rsipa-complete");
        attendu(() -> new EvaluationRsipa.Provenance(ORIGINE, "e", null, LE), "provenance-rsipa-complete");
        attendu(() -> new EvaluationRsipa.Provenance(ORIGINE, "e", " ", LE), "provenance-rsipa-complete");
        attendu(() -> new EvaluationRsipa.Provenance(ORIGINE, "e", "agent", null), "provenance-rsipa-complete");
        attendu(() -> new EvaluationRsipa.Origine(null, "abc", 2, 0), "origine-rsipa-complete");
        attendu(() -> new EvaluationRsipa.Origine(" ", "abc", 2, 0), "origine-rsipa-complete");
        attendu(() -> new EvaluationRsipa.Origine("a.csv", null, 2, 0), "origine-rsipa-complete");
        attendu(() -> new EvaluationRsipa.Origine("a.csv", " ", 2, 0), "origine-rsipa-complete");
        attendu(() -> new EvaluationRsipa.Origine("a.csv", "abc", 1, 0), "origine-rsipa-complete");
        attendu(() -> new EvaluationRsipa.Origine("a.csv", "abc", 2, -1), "origine-rsipa-complete");
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        IdentifiantEtablissement ici = new IdentifiantEtablissement("SQ-GIM");
        attendu(() -> new EvaluationRsipa(null, usager, ici, CONTENU, provenance), "evaluation-rsipa-complete");
        attendu(() -> new EvaluationRsipa(UUID.randomUUID(), null, ici, CONTENU, provenance), "evaluation-rsipa-complete");
        attendu(() -> new EvaluationRsipa(UUID.randomUUID(), usager, null, CONTENU, provenance),
                "evaluation-rsipa-complete");
        attendu(() -> new EvaluationRsipa(UUID.randomUUID(), usager, ici, null, provenance), "evaluation-rsipa-complete");
        attendu(() -> new EvaluationRsipa(UUID.randomUUID(), usager, ici, CONTENU, null), "evaluation-rsipa-complete");
    }
}
