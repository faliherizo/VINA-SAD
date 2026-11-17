package ca.vinaitsolution.telesoin.domain.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * D'où vient un questionnaire, et à quelles conditions il peut servir.
 *
 * <p>La section 10.3 demande d'utiliser des questionnaires validés « lorsque les droits le
 * permettent ». Deux obstacles s'y cachent : les instruments normalisés sont sous licence et ne
 * peuvent être distribués avec le produit — celui-là ne se lève pas par du code — et rien ne disait
 * si l'établissement avait le droit de s'en servir. C'est le second que ces règles ferment.
 *
 * <p>La distinction qui porte tout : <strong>ne pas savoir n'est pas savoir que c'est libre</strong>.
 * Les confondre revient à traiter l'ignorance comme une autorisation, ce qui est précisément
 * l'erreur qu'un audit relève.
 */
@DisplayName("Provenance d'un questionnaire")
class ProvenanceQuestionnaireTest {

    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    private static ProvenanceQuestionnaire sousLicence() {
        return new ProvenanceQuestionnaire("PHQ-9", CAPITALE, Licence.SOUS_LICENCE,
                "Pfizer Inc.", "Kroenke & Spitzer, 2001", null, null);
    }

    @Nested
    @DisplayName("Ce qu'une provenance refuse d'être")
    class Invariantes {

        @Test
        @DisplayName("elle porte son code, son établissement et son régime de droits")
        void exigeSesElements() {
            assertThatThrownBy(() -> new ProvenanceQuestionnaire(null, CAPITALE, Licence.LIBRE,
                    null, null, null, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("code");
            assertThatThrownBy(() -> new ProvenanceQuestionnaire("  ", CAPITALE, Licence.LIBRE,
                    null, null, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ProvenanceQuestionnaire("PHQ-9", null, Licence.LIBRE,
                    null, null, null, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("établissement");
            assertThatThrownBy(() -> new ProvenanceQuestionnaire("PHQ-9", CAPITALE, null,
                    null, null, null, null))
                    .as("ne pas savoir se déclare, et se distingue de « libre »")
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("se distingue");
        }

        @Test
        @DisplayName("un instrument sous licence nomme son détenteur")
        void licenceSansDetenteur() {
            /*
             * Sans lui, le droit d'usage ne peut être ni vérifié ni renouvelé : personne ne sait à
             * qui s'adresser, et l'échéance passe sans que rien ne le signale.
             */
            assertThatThrownBy(() -> new ProvenanceQuestionnaire("PHQ-9", CAPITALE,
                    Licence.SOUS_LICENCE, null, null, null, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("détenteur");
            assertThatThrownBy(() -> new ProvenanceQuestionnaire("PHQ-9", CAPITALE,
                    Licence.SOUS_LICENCE, "   ", null, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un droit confirmé porte à la fois qui l'a vérifié et quand")
        void imputationComplete() {
            // Un drapeau « autorisé » ne dit rien à un vérificateur, et personne ne se souvient six
            // mois plus tard sur quelle base la case a été cochée.
            assertThatThrownBy(() -> new ProvenanceQuestionnaire("PHQ-9", CAPITALE,
                    Licence.SOUS_LICENCE, "Pfizer Inc.", null, "pilote.clinique", null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("qui l'a vérifié");
            assertThatThrownBy(() -> new ProvenanceQuestionnaire("PHQ-9", CAPITALE,
                    Licence.SOUS_LICENCE, "Pfizer Inc.", null, null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("les champs vides valent absence, et les espaces de bord sont écartés")
        void normalisation() {
            ProvenanceQuestionnaire provenance = new ProvenanceQuestionnaire("PHQ-9", CAPITALE,
                    Licence.A_ETABLIR, "  ", "  Kroenke, 2001  ", null, null);

            assertThat(provenance.sourceEventuelle()).isEmpty();
            assertThat(provenance.referenceEventuelle()).contains("Kroenke, 2001");
        }
    }

    @Nested
    @DisplayName("Ce qui décide de la publication")
    class Publication {

        @Test
        @DisplayName("un questionnaire rédigé sur place se publie sans condition")
        void redigeSurPlace() {
            ProvenanceQuestionnaire maison =
                    ProvenanceQuestionnaire.redigeSurPlace("MPOC-J", CAPITALE);

            assertThat(maison.licence()).isEqualTo(Licence.LIBRE);
            assertThat(maison.estPubliable()).isTrue();
            assertThat(maison.droitDUsageConfirme()).isFalse();
            maison.exigerPubliable();
        }

        @Test
        @DisplayName("un régime à établir n'empêche pas de publier : il signale une vérification due")
        void regimeAEtablir() {
            /*
             * Bloquer ici arrêterait la mise en service de tout questionnaire dont personne n'a
             * encore documenté l'origine — c'est-à-dire de presque tous, au début. Seule la licence
             * engage l'établissement.
             */
            ProvenanceQuestionnaire aEtablir = new ProvenanceQuestionnaire("MPOC-J", CAPITALE,
                    Licence.A_ETABLIR, null, null, null, null);

            assertThat(aEtablir.estPubliable()).isTrue();
            assertThat(Licence.A_ETABLIR.exigeUnDroitDUsage()).isFalse();
        }

        @Test
        @DisplayName("un instrument sous licence sans droit acquis n'est pas publiable")
        void sousLicenceSansDroit() {
            ProvenanceQuestionnaire instrument = sousLicence();

            assertThat(instrument.estPubliable()).isFalse();
            assertThatThrownBy(instrument::exigerPubliable)
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("PHQ-9")
                    .hasMessageContaining("Pfizer Inc.")
                    .hasMessageContaining("n'a pas le droit de présenter");
        }

        @Test
        @DisplayName("confirmer le droit rend l'instrument publiable, et impute la vérification")
        void confirmerLeDroit() {
            ProvenanceQuestionnaire confirmee =
                    sousLicence().confirmerLeDroitDUsage("pilote.clinique", MAINTENANT);

            assertThat(confirmee.droitDUsageConfirme()).isTrue();
            assertThat(confirmee.confirmePar()).isEqualTo("pilote.clinique");
            assertThat(confirmee.confirmeA()).isEqualTo(MAINTENANT);
            assertThat(confirmee.estPubliable()).isTrue();
            confirmee.exigerPubliable();
        }

        @Test
        @DisplayName("une confirmation est toujours imputable et datée")
        void confirmationImputable() {
            ProvenanceQuestionnaire instrument = sousLicence();

            assertThatThrownBy(() -> instrument.confirmerLeDroitDUsage(null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("imputable");
            assertThatThrownBy(() -> instrument.confirmerLeDroitDUsage("  ", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> instrument.confirmerLeDroitDUsage("pilote.clinique", null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("date");
        }

        @Test
        @DisplayName("retirer le droit rend l'instrument impubliable de nouveau")
        void retirerLeDroit() {
            // Un droit expire. Sans ce retrait, un instrument resterait publiable des années après
            // la fin de la licence, et rien dans le système ne le dirait.
            ProvenanceQuestionnaire retiree = sousLicence()
                    .confirmerLeDroitDUsage("pilote.clinique", MAINTENANT)
                    .retirerLeDroitDUsage();

            assertThat(retiree.droitDUsageConfirme()).isFalse();
            assertThat(retiree.estPubliable()).isFalse();
            assertThat(retiree.source())
                    .as("le détenteur demeure : c'est à lui qu'on redemandera le droit")
                    .isEqualTo("Pfizer Inc.");
        }

        @Test
        @DisplayName("chaque régime porte un libellé lisible, et un seul exige un droit")
        void regimes() {
            for (Licence licence : Licence.values()) {
                assertThat(licence.libelle()).as("libellé de %s", licence).isNotBlank();
                assertThat(licence.exigeUnDroitDUsage())
                        .as("droit exigé pour %s", licence)
                        .isEqualTo(licence == Licence.SOUS_LICENCE);
            }
        }
    }
}
