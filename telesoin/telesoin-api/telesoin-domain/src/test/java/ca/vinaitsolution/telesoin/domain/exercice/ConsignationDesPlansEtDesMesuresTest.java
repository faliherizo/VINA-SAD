package ca.vinaitsolution.telesoin.domain.exercice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Devis 4.1 (ADR-0056) : les plans d'intervention et les mesures relèvent des mêmes règles de consignation que
 * les notes et les formulaires, et le refus dit en clair quel geste est réservé.
 */
@DisplayName("Consignation des plans et des mesures")
class ConsignationDesPlansEtDesMesuresTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantValeur INFIRMIERE = new IdentifiantValeur(UUID.randomUUID());
    private static final IdentifiantValeur TRAVAIL_SOCIAL = new IdentifiantValeur(UUID.randomUUID());
    private static final SignatureDeVersion ADMIN =
            new SignatureDeVersion("admin.essai", Instant.parse("2026-11-21T12:00:00Z"));

    @ParameterizedTest(name = "{0} : « {1} »")
    @CsvSource(delimiter = '|', value = {
        "TYPE_DE_NOTE        | consigner ce type de note",
        "FICHE_DE_FORMULAIRE | remplir ce formulaire",
        "TYPE_DE_PLAN        | rédiger ce type de plan d'intervention",
        "PARAMETRE_DE_MESURE | saisir ce paramètre pour un usager"})
    @DisplayName("chaque catégorie d'information clinique nomme le geste que son refus réserve")
    void refusEnClair(NatureDeConsignation nature, String geste) {
        RegleDeConsignation regle = new RegleDeConsignation(ICI, nature, "REFERENCE", Set.of(INFIRMIERE), true,
                Optional.of(ADMIN));

        assertThat(nature.geste()).isEqualTo(geste);
        assertThatThrownBy(() -> regle.exigerOuverteA(new ChampsDExercice(Set.of(TRAVAIL_SOCIAL))))
                .isInstanceOf(ChampDExerciceNonAutorise.class)
                .hasMessage("Votre champ d'exercice ne vous permet pas de " + geste
                        + " : l'établissement le réserve à d'autres catégories d'intervenants.");
        assertThatCode(() -> regle.exigerOuverteA(new ChampsDExercice(Set.of(INFIRMIERE)))).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("sans règle définie, un type de plan et un paramètre restent ouverts à tous, comme avant")
    void parDefautOuvert() {
        for (NatureDeConsignation nature : new NatureDeConsignation[] {NatureDeConsignation.TYPE_DE_PLAN,
            NatureDeConsignation.PARAMETRE_DE_MESURE}) {
            RegleDeConsignation regle = RegleDeConsignation.parDefaut(ICI, nature, "GLYCEMIE");

            assertThat(regle.estParDefaut()).isTrue();
            assertThat(regle.estOuverteA(ChampsDExercice.aucun())).isTrue();
        }
    }

    @Test
    @DisplayName("les natures s'ajoutent en fin de liste : l'ordre enregistré des deux premières ne change pas")
    void ordreStable() {
        assertThat(NatureDeConsignation.values()).containsExactly(NatureDeConsignation.TYPE_DE_NOTE,
                NatureDeConsignation.FICHE_DE_FORMULAIRE, NatureDeConsignation.TYPE_DE_PLAN,
                NatureDeConsignation.PARAMETRE_DE_MESURE, NatureDeConsignation.PROBLEME_DE_SANTE,
                NatureDeConsignation.ALLERGIE, NatureDeConsignation.MEDICATION, NatureDeConsignation.CONSULTATION,
                NatureDeConsignation.ADMINISTRATION_DE_MEDICAMENT, NatureDeConsignation.SUIVI_DE_LA_MEDICATION);
    }
}
