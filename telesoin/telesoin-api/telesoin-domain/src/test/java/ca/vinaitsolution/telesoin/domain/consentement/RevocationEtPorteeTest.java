package ca.vinaitsolution.telesoin.domain.consentement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Révocation d'un consentement, et ce que sa portée autorise dans le temps.
 *
 * <p>Un consentement est ce qui ouvre le dossier d'une personne à quelqu'un d'autre. Ses bornes
 * temporelles décident donc, à chaque requête, si un proche aidant voit ou ne voit pas — et une
 * erreur de borne ne se remarque pas : tout continue de fonctionner, simplement pour quelqu'un qui
 * n'aurait plus dû voir.
 */
class RevocationEtPorteeTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantEtablissement CAPITALE = new IdentifiantEtablissement("SQ-CN");
    private static final Instant ACCORD = Instant.parse("2026-08-01T12:00:00Z");

    private static Consentement accorde(PorteeConsentement portee) {
        return Consentement.accorder(USAGER, CAPITALE,
                new Consentement.Beneficiaire("proche.demonstration", TypesDeBeneficiaireDEssai.PROCHE_AIDANT,
                        portee),
                ACCORD, "inf.tremblay");
    }

    @Nested
    @DisplayName("Bornes temporelles")
    class Bornes {

        @Test
        @DisplayName("il n'autorise rien avant d'avoir été accordé")
        void inactifAvantLAccord() {
            Consentement consentement = accorde(PorteeConsentement.soutienComplet());

            assertThat(consentement.estActifA(ACCORD.minus(Duration.ofSeconds(1)))).isFalse();
            assertThat(consentement.estActifA(ACCORD))
                    .as("l'instant de l'accord est déjà couvert")
                    .isTrue();
        }

        @Test
        @DisplayName("il cesse d'autoriser à l'instant de la révocation, non le lendemain")
        void inactifDesLaRevocation() {
            Consentement consentement = accorde(PorteeConsentement.soutienComplet());
            Instant revocation = ACCORD.plus(Duration.ofDays(10));
            consentement.revoquer("Cette personne ne m'accompagne plus.", revocation);

            assertThat(consentement.estActifA(revocation.minus(Duration.ofSeconds(1)))).isTrue();
            assertThat(consentement.estActifA(revocation))
                    .as("le retrait prend effet à la requête suivante, pas à la fin de la journée")
                    .isFalse();
        }
    }

    @Nested
    @DisplayName("Révocation")
    class Revocation {

        @Test
        @DisplayName("elle est irréversible : on ne révoque pas deux fois")
        void irreversible() {
            /*
             * Redonner un accès suppose de recueillir un nouveau consentement, ce qui laisse une
             * trace distincte. Réactiver l'ancien effacerait le fait qu'il y a eu retrait.
             */
            Consentement consentement = accorde(PorteeConsentement.consultationSeule());
            consentement.revoquer("motif", ACCORD.plus(Duration.ofDays(1)));

            assertThatThrownBy(() -> consentement.revoquer("encore", ACCORD.plus(Duration.ofDays(2))))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà révoqué");
        }

        @Test
        @DisplayName("elle ne précède pas l'accord")
        void jamaisAvantLAccord() {
            Consentement consentement = accorde(PorteeConsentement.consultationSeule());

            assertThatThrownBy(() ->
                    consentement.revoquer("motif", ACCORD.minus(Duration.ofDays(1))))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("avant d'avoir été accordé");
        }
    }

    @Nested
    @DisplayName("Portée")
    class Portee {

        @Test
        @DisplayName("consultation seule n'ouvre ni la saisie ni les avis")
        void consultationSeule() {
            Consentement consentement = accorde(PorteeConsentement.consultationSeule());
            Instant pendant = ACCORD.plus(Duration.ofDays(1));

            assertThat(consentement.autoriseLaConsultationA(pendant)).isTrue();
            assertThat(consentement.autoriseLaSaisieA(pendant)).isFalse();
            assertThat(consentement.autoriseLesNotificationsA(pendant)).isFalse();
        }

        @Test
        @DisplayName("le soutien complet ouvre les trois, et la révocation les referme ensemble")
        void soutienCompletPuisRevocation() {
            Consentement consentement = accorde(PorteeConsentement.soutienComplet());
            Instant pendant = ACCORD.plus(Duration.ofDays(1));

            assertThat(consentement.autoriseLaConsultationA(pendant)).isTrue();
            assertThat(consentement.autoriseLaSaisieA(pendant)).isTrue();
            assertThat(consentement.autoriseLesNotificationsA(pendant)).isTrue();

            consentement.revoquer("retrait", pendant);

            assertThat(consentement.autoriseLaConsultationA(pendant)).isFalse();
            assertThat(consentement.autoriseLaSaisieA(pendant)).isFalse();
            assertThat(consentement.autoriseLesNotificationsA(pendant)).isFalse();
        }

        @Test
        @DisplayName("une portée est refusée si elle n'accorde rien du tout")
        void refuseUnePorteeVide() {
            /*
             * Un consentement qui n'autorise rien n'est pas un consentement : c'est une ligne au
             * dossier qui laisse croire qu'un accès existe.
             */
            assertThatThrownBy(() -> accorde(new PorteeConsentement(false, false, false)))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }
}
