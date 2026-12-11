package ca.vinaitsolution.telesoin.domain.questionnaire;

import static ca.vinaitsolution.telesoin.domain.questionnaire.FormulaireEnrichiTest.question;
import static ca.vinaitsolution.telesoin.domain.questionnaire.FormulaireEnrichiTest.version;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Un texte du dossier repris par un formulaire (US-614, ADR-0217) : ramené à ce qu'une réponse admet, pour que la
 * saisie le garde et que sa provenance survive à l'enregistrement.
 */
@DisplayName("Extrait du dossier repris par un formulaire (US-614)")
class ExtraitDuDossierTest {

    private static final Instant LE = Instant.parse("2026-12-11T15:00:00Z");
    private static final String SOURCE = "NOTE.DERNIERE";
    private static final String LIBELLE = "Dernière note d'intervention";

    @Test
    @DisplayName("sans blanc de bord, et intact s'il tient dans une réponse")
    void intact() {
        OrigineDuPreremplissage lue = OrigineDuPreremplissage.extrait(SOURCE, LIBELLE, "  Pansement refait.\n", LE);

        assertThat(lue.valeurLue()).isEqualTo("Pansement refait.");
        assertThat(lue.source()).isEqualTo(SOURCE);
        assertThat(lue.dateDeLaDonnee()).isEqualTo(LE);
        String juste = "x".repeat(OrigineDuPreremplissage.LONGUEUR_LUE_MAXIMALE);
        assertThat(OrigineDuPreremplissage.extrait(SOURCE, LIBELLE, juste, LE).valeurLue()).isEqualTo(juste);
    }

    @Test
    @DisplayName("coupé avec une ellipse au-delà de la longueur d'une réponse, sans blanc avant l'ellipse")
    void coupe() {
        String long_ = "a".repeat(OrigineDuPreremplissage.LONGUEUR_LUE_MAXIMALE - 2) + " " + "b".repeat(50);

        String lue = OrigineDuPreremplissage.extrait(SOURCE, LIBELLE, long_, LE).valeurLue();

        assertThat(lue).hasSizeLessThanOrEqualTo(OrigineDuPreremplissage.LONGUEUR_LUE_MAXIMALE).endsWith("a…");
        assertThat(OrigineDuPreremplissage.LONGUEUR_LUE_MAXIMALE).isEqualTo(SaisieEnCours.LONGUEUR_MAXIMALE);
    }

    @Test
    @DisplayName("un texte absent reste refusé comme toute provenance sans valeur")
    void absent() {
        assertThatThrownBy(() -> OrigineDuPreremplissage.extrait(SOURCE, LIBELLE, null, LE))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("une saisie préremplie d'un extrait coupé le garde, et la provenance survit à l'enregistrement")
    void survitALaSaisie() {
        VersionQuestionnaire version = version(Destination.INTERVENANT, List.of(
                question("NOTE", TypeQuestion.TEXTE, new ProprietesDuChamp(null, null, null, SOURCE))),
                List.of(), List.of(), Applicabilite.UNIVERSELLE);
        OrigineDuPreremplissage lue = OrigineDuPreremplissage.extrait(SOURCE, LIBELLE, "n".repeat(3000) + "  ", LE);
        SaisieEnCours saisie = SaisieEnCours.ouvrir(new SaisieEnCours.Ouverture(UUID.randomUUID(),
                IdentifiantEtablissement.capitaleNationale(), new IdentifiantUsager(UUID.randomUUID()), "inf.roy",
                null, LE), version, Map.of("NOTE", lue));

        saisie.enregistrer("inf.roy", Map.of("NOTE", lue.valeurLue()), version, LE.plusSeconds(60));

        assertThat(saisie.origines()).containsKey("NOTE");
    }
}
