package ca.vinaitsolution.telesoin.domain.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.exercice.MotifDeCorrection;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.RegleDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Devis 4.6 et 4.7 (ADR-0039) : une fiche de formulaire se corrige par ajout, motivée selon sa règle. */
@DisplayName("Correction d'une fiche de formulaire")
class CorrectionDeFicheTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager RITA = new IdentifiantUsager(UUID.randomUUID());
    private static final Instant AVANT = Instant.parse("2026-11-18T10:00:00Z");
    private static final Instant APRES = Instant.parse("2026-11-19T10:00:00Z");

    private static ReponseQuestionnaire fiche(String code, int version, Instant le, String risque) {
        return new ReponseQuestionnaire(UUID.randomUUID(), RITA, ICI, code, version, le, "inf.essai",
                ModeCollecte.SAISIE_INTERVENANT, Map.of("RISQUE", risque));
    }

    private static MotifDeCorrection motif(boolean exige, String saisi) {
        return new RegleDeConsignation(ICI, NatureDeConsignation.FICHE_DE_FORMULAIRE, "GRILLE", Set.of(), exige,
                Optional.empty()).motif(saisi);
    }

    @Test
    @DisplayName("lie la corrective à l'originale, avec motif, auteur et instant de la corrective")
    void corriger() {
        ReponseQuestionnaire originale = fiche("GRILLE", 2, AVANT, "FAIBLE");
        ReponseQuestionnaire corrective = fiche("GRILLE", 2, APRES, "ELEVE");

        CorrectionDeFiche correction = CorrectionDeFiche.corriger(originale, corrective, motif(true, "Score mal saisi"));

        assertThat(correction.ficheCorrigee()).isEqualTo(originale.identifiant());
        assertThat(correction.ficheCorrective()).isEqualTo(corrective.identifiant());
        assertThat(correction.motif()).isEqualTo("Score mal saisi");
        assertThat(correction.auteur()).isEqualTo("inf.essai");
        assertThat(correction.consigneeA()).isEqualTo(APRES);
        assertThat(correction.usager()).isEqualTo(RITA);
        assertThat(correction.etablissement()).isEqualTo(ICI);
        assertThat(CorrectionDeFiche.corriger(originale, corrective, motif(false, null)).motif()).isNull();
    }

    @Test
    @DisplayName("refuse une correction identique, d'un autre formulaire, d'une autre version, d'un autre usager ou antérieure")
    void refus() {
        ReponseQuestionnaire originale = fiche("GRILLE", 2, AVANT, "FAIBLE");
        MotifDeCorrection motif = motif(true, "Erreur");

        assertThatThrownBy(() -> CorrectionDeFiche.corriger(originale, fiche("GRILLE", 2, APRES, "FAIBLE"), motif))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ne change aucune réponse");
        assertThatThrownBy(() -> CorrectionDeFiche.corriger(originale, fiche("AUTRE", 2, APRES, "ELEVE"), motif))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("même formulaire");
        assertThatThrownBy(() -> CorrectionDeFiche.corriger(originale, fiche("GRILLE", 3, APRES, "ELEVE"), motif))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("même version");
        ReponseQuestionnaire autreUsager = new ReponseQuestionnaire(UUID.randomUUID(),
                new IdentifiantUsager(UUID.randomUUID()), ICI, "GRILLE", 2, APRES, "inf.essai",
                ModeCollecte.SAISIE_INTERVENANT, Map.of("RISQUE", "ELEVE"));
        assertThatThrownBy(() -> CorrectionDeFiche.corriger(originale, autreUsager, motif))
                .isInstanceOf(RegleMetierViolee.class);
        ReponseQuestionnaire ailleurs = new ReponseQuestionnaire(UUID.randomUUID(), RITA,
                new IdentifiantEtablissement("AILLEURS"), "GRILLE", 2, APRES, "inf.essai",
                ModeCollecte.SAISIE_INTERVENANT, Map.of("RISQUE", "ELEVE"));
        assertThatThrownBy(() -> CorrectionDeFiche.corriger(originale, ailleurs, motif))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> CorrectionDeFiche.corriger(originale,
                fiche("GRILLE", 2, AVANT.minusSeconds(60), "ELEVE"), motif))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("suit la fiche");
        assertThatThrownBy(() -> CorrectionDeFiche.corriger(originale, fiche("GRILLE", 2, APRES, "ELEVE"), null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("règle de son formulaire");
    }

    @Test
    @DisplayName("une correction désigne deux fiches distinctes, son usager, son auteur et son instant")
    void invariantes() {
        UUID une = UUID.randomUUID();
        UUID autre = UUID.randomUUID();
        assertThatThrownBy(() -> new CorrectionDeFiche(UUID.randomUUID(), ICI, RITA, une, une, null, "a", APRES))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("elle-même");
        Object[][] incomplets = {
            {null, ICI, RITA, une, autre, "a", APRES}, {UUID.randomUUID(), null, RITA, une, autre, "a", APRES},
            {UUID.randomUUID(), ICI, null, une, autre, "a", APRES}, {UUID.randomUUID(), ICI, RITA, null, autre, "a", APRES},
            {UUID.randomUUID(), ICI, RITA, une, null, "a", APRES}, {UUID.randomUUID(), ICI, RITA, une, autre, null, APRES},
            {UUID.randomUUID(), ICI, RITA, une, autre, " ", APRES}, {UUID.randomUUID(), ICI, RITA, une, autre, "a", null}};
        for (Object[] champs : incomplets) {
            assertThatThrownBy(() -> new CorrectionDeFiche((UUID) champs[0], (IdentifiantEtablissement) champs[1],
                    (IdentifiantUsager) champs[2], (UUID) champs[3], (UUID) champs[4], null, (String) champs[5],
                    (Instant) champs[6])).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("désigne");
        }
    }
}
