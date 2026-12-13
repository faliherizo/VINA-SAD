package ca.vinaitsolution.telesoin.domain.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.usager.FinDuSuiviDuCompte.Decision;
import ca.vinaitsolution.telesoin.domain.usager.FinDuSuiviDuCompte.EtatDuCompte;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Cycle de vie du compte de l'usager (US-645, ADR-0244)")
class CycleDeVieDuCompteTest {

    private static final Instant MAINTENANT = Instant.parse("2026-12-13T15:00:00Z");
    private static final UUID EPISODE = new UUID(0x645, 1);
    private static final DelaiDeSuspensionApresLeSuivi TRENTE_JOURS = DelaiDeSuspensionApresLeSuivi.parDefaut();

    private static SuiviDeLaFiche closIlYA(Duration duree) {
        return new SuiviDeLaFiche(false, Optional.of(new SuiviDeLaFiche.Cloture(EPISODE, MAINTENANT.minus(duree))));
    }

    private static final SuiviDeLaFiche OUVERT = new SuiviDeLaFiche(true, Optional.empty());

    @Nested
    @DisplayName("fin du suivi")
    class FinDuSuivi {

        @Test
        @DisplayName("le dernier épisode clos depuis le délai, jour pour jour : suspendre")
        void suspendreAuDelai() {
            assertThat(FinDuSuiviDuCompte.decider(EtatDuCompte.ACTIF, closIlYA(Duration.ofDays(30)), TRENTE_JOURS,
                    MAINTENANT)).isEqualTo(Decision.SUSPENDRE);
            assertThat(FinDuSuiviDuCompte.decider(EtatDuCompte.ACTIF, closIlYA(Duration.ofDays(45)), TRENTE_JOURS,
                    MAINTENANT)).isEqualTo(Decision.SUSPENDRE);
        }

        @Test
        @DisplayName("le délai court encore, d'une seconde : rien, l'usager lit ses derniers messages")
        void delaiNonEchu() {
            assertThat(FinDuSuiviDuCompte.decider(EtatDuCompte.ACTIF,
                    closIlYA(Duration.ofDays(30).minusSeconds(1)), TRENTE_JOURS, MAINTENANT)).isEqualTo(Decision.AUCUNE);
        }

        @Test
        @DisplayName("un épisode ouvert, ou une fiche jamais suivie : le compte actif reste ouvert")
        void suiviEnCoursOuJamaisSuivi() {
            assertThat(FinDuSuiviDuCompte.decider(EtatDuCompte.ACTIF, OUVERT, TRENTE_JOURS, MAINTENANT))
                    .isEqualTo(Decision.AUCUNE);
            assertThat(FinDuSuiviDuCompte.decider(EtatDuCompte.ACTIF, SuiviDeLaFiche.jamaisSuivie(), TRENTE_JOURS,
                    MAINTENANT)).isEqualTo(Decision.AUCUNE);
        }

        @Test
        @DisplayName("suspendu pour la fin du suivi : un épisode rouvert le réactive, sinon il reste suspendu")
        void reinscription() {
            assertThat(FinDuSuiviDuCompte.decider(EtatDuCompte.SUSPENDU_POUR_LA_FIN_DU_SUIVI, OUVERT, TRENTE_JOURS,
                    MAINTENANT)).isEqualTo(Decision.REACTIVER);
            assertThat(FinDuSuiviDuCompte.decider(EtatDuCompte.SUSPENDU_POUR_LA_FIN_DU_SUIVI,
                    closIlYA(Duration.ofDays(90)), TRENTE_JOURS, MAINTENANT)).isEqualTo(Decision.AUCUNE);
        }

        @Test
        @DisplayName("suspendu pour un autre motif (décès, fusion) ou désactivé : la fin du suivi n'y touche pas")
        void autreMotif() {
            assertThat(FinDuSuiviDuCompte.decider(EtatDuCompte.AUTRE, OUVERT, TRENTE_JOURS, MAINTENANT))
                    .isEqualTo(Decision.AUCUNE);
            assertThat(FinDuSuiviDuCompte.decider(EtatDuCompte.AUTRE, closIlYA(Duration.ofDays(90)), TRENTE_JOURS,
                    MAINTENANT)).isEqualTo(Decision.AUCUNE);
        }
    }

    @Nested
    @DisplayName("délai et suivi")
    class DelaiEtSuivi {

        @ParameterizedTest
        @ValueSource(ints = {0, 366, -1})
        @DisplayName("le délai va de 1 à 365 jours")
        void horsBornes(int jours) {
            assertThatThrownBy(() -> new DelaiDeSuspensionApresLeSuivi(jours)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("1 à 365");
        }

        @Test
        @DisplayName("30 jours par défaut; les bornes sont admises")
        void bornes() {
            assertThat(DelaiDeSuspensionApresLeSuivi.parDefaut().duree()).isEqualTo(Duration.ofDays(30));
            assertThat(new DelaiDeSuspensionApresLeSuivi(1).jours()).isEqualTo(1);
            assertThat(new DelaiDeSuspensionApresLeSuivi(365).jours()).isEqualTo(365);
        }

        @Test
        @DisplayName("le suivi et sa clôture se nomment toujours")
        void suiviComplet() {
            assertThatThrownBy(() -> new SuiviDeLaFiche(false, null)).isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new SuiviDeLaFiche.Cloture(null, MAINTENANT))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new SuiviDeLaFiche.Cloture(EPISODE, null))
                    .isInstanceOf(NullPointerException.class);
            assertThat(SuiviDeLaFiche.jamaisSuivie()).isEqualTo(new SuiviDeLaFiche(false, Optional.empty()));
        }
    }

    @Nested
    @DisplayName("invitation réémise d'un compte repris")
    class CompteRepris {

        private InvitationAuPortailDeLUsager invitation() {
            SecureRandom aleatoire = new SecureRandom();
            return InvitationAuPortailDeLUsager.emettre(new InvitationAuPortailDeLUsager.Destination(
                            new IdentifiantUsager(EPISODE), IdentifiantEtablissement.capitaleNationale(),
                            Optional.empty()),
                    new InvitationAuPortailDeLUsager.Emission("inf.julie", MAINTENANT, DureeDeLInvitation.parDefaut()),
                    nombre -> {
                        byte[] octets = new byte[nombre];
                        aleatoire.nextBytes(octets);
                        return octets;
                    }).invitation();
        }

        @Test
        @DisplayName("consommée pour le compte repris, même d'avant l'identifiant attribué, second facteur retenu")
        void consommee() {
            InvitationAuPortailDeLUsager invitation = invitation();
            invitation.consommerPourLeCompteRepris(MAINTENANT, "louise.tremblay", true);
            assertThat(invitation.etatA(MAINTENANT)).isEqualTo(EtatDeLInvitation.CONSOMMEE);
            assertThat(invitation.activation().compteOuvert()).isEqualTo("louise.tremblay");
            assertThat(invitation.activation().secondFacteurImpose()).isTrue();
        }

        @Test
        @DisplayName("sans compte nommé, ou déjà consommée, elle ne se consomme pas")
        void refusee() {
            InvitationAuPortailDeLUsager invitation = invitation();
            assertThatThrownBy(() -> invitation.consommerPourLeCompteRepris(MAINTENANT, " ", false))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("nomme le compte");
            assertThatThrownBy(() -> invitation.consommerPourLeCompteRepris(MAINTENANT, null, false))
                    .isInstanceOf(RegleMetierViolee.class);
            invitation.consommerPourLeCompteRepris(MAINTENANT, "u7kq-3mpx-9w", false);
            assertThatThrownBy(() -> invitation.consommerPourLeCompteRepris(MAINTENANT, "u7kq-3mpx-9w", false))
                    .isInstanceOf(InvitationNonActive.class);
        }
    }

    @Test
    @DisplayName("les refus typés du cycle de vie portent leur clé")
    void refus() {
        assertThat(new CompteDUsagerSuspendu().getMessage()).contains("suspendu");
        assertThat(new CompteDUsagerIntrouvable().getMessage()).contains("aucun compte");
    }
}
