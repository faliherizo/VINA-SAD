package ca.vinaitsolution.telesoin.domain.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.SituationDeSaisie;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Devis 4.9 (ADR-0056) : un type de plan se cible comme un formulaire enrichi. */
@DisplayName("Ciblage d'un type de plan")
class CiblageDuTypeDePlanTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantValeur PTI = new IdentifiantValeur(UUID.randomUUID());
    private static final SignatureDeVersion PILOTE =
            new SignatureDeVersion("pilote.essai", Instant.parse("2026-11-21T12:00:00Z"));
    private static final Applicabilite INFIRMIERES_A_DOMICILE = new Applicabilite(Set.of("INFIRMIERE"), Set.of(),
            Set.of(), Set.of(), Set.of(), Set.of("DOMICILE"));

    private static SituationDeSaisie situation(String profession, String contexte) {
        return new SituationDeSaisie(Optional.ofNullable(profession), Set.of(), Set.of(), Set.of(), Optional.empty(),
                Optional.ofNullable(contexte));
    }

    @Test
    @DisplayName("sans ciblage, un type est proposé partout, même dans une situation inconnue")
    void universel() {
        CiblageDuTypeDePlan ciblage = CiblageDuTypeDePlan.universel(ICI, PTI);

        assertThat(ciblage.estParDefaut()).isTrue();
        assertThat(ciblage.applicabilite().estUniverselle()).isTrue();
        assertThat(ciblage.motifsDeNonApplicabilite(SituationDeSaisie.inconnue())).isEmpty();
        assertThatCode(() -> ciblage.exigerApplicableA(SituationDeSaisie.inconnue())).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("un type ciblé n'est proposé qu'aux situations visées, et le refus nomme chaque dimension")
    void cible() {
        CiblageDuTypeDePlan ciblage = new CiblageDuTypeDePlan(ICI, PTI, INFIRMIERES_A_DOMICILE, Optional.of(PILOTE));

        assertThat(ciblage.estParDefaut()).isFalse();
        assertThat(ciblage.motifsDeNonApplicabilite(situation("INFIRMIERE", "DOMICILE"))).isEmpty();
        assertThat(ciblage.motifsDeNonApplicabilite(situation("TRAVAILLEUR_SOCIAL", null)))
                .containsExactly("profession hors de : INFIRMIERE", "contexte d'intervention hors de : DOMICILE");
        assertThatThrownBy(() -> ciblage.exigerApplicableA(situation("TRAVAILLEUR_SOCIAL", "DOMICILE")))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessage("Ce type de plan n'est pas proposé dans cette situation (profession hors de : INFIRMIERE).");
    }

    @Test
    @DisplayName("un ciblage désigne son établissement et son type; ses absences valent universel et sans auteur")
    void construction() {
        CiblageDuTypeDePlan sansRegle = new CiblageDuTypeDePlan(ICI, PTI, null, null);

        assertThat(sansRegle.applicabilite()).isEqualTo(Applicabilite.UNIVERSELLE);
        assertThat(sansRegle.definition()).isEmpty();
        assertThatThrownBy(() -> new CiblageDuTypeDePlan(null, PTI, null, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new CiblageDuTypeDePlan(ICI, null, null, null))
                .isInstanceOf(RegleMetierViolee.class);
    }
}
