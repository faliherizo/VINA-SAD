package ca.vinaitsolution.telesoin.domain.communication.echanges;

import static ca.vinaitsolution.telesoin.domain.communication.echanges.Essais.ICI;
import static ca.vinaitsolution.telesoin.domain.communication.echanges.Essais.apres;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Appel de fil : invités, présents, fin par le dernier, manqué, sonnerie expirée (ADR-0182)")
class AppelDeFilTest {

    private final Fil fil = Essais.comite();

    private AppelDeFil lancer(String par, long secondes) {
        return AppelDeFil.lancer(new AppelDeFil.Lancement(new UUID(8, 8), fil.identifiant(), ICI, par,
                apres(secondes), true), fil);
    }

    @Nested
    @DisplayName("Lancement")
    class Lancement {

        @Test
        @DisplayName("l'appelant entre d'office, les autres participants sont invités, la salle est opaque")
        void lance() {
            AppelDeFil appel = lancer("inf.gagnon", 20);

            assertThat(appel.etat()).isEqualTo(EtatDeLAppelDeFil.SONNE);
            assertThat(appel.invite("inf.gagnon")).get().extracting(AppelDeFil.Invite::etat)
                    .isEqualTo(EtatDeLInvite.PRESENT);
            assertThat(appel.invite("inf.roy")).get().extracting(AppelDeFil.Invite::etat)
                    .isEqualTo(EtatDeLInvite.INVITE);
            assertThat(appel.estInvite("inf.tiers")).isFalse();
            assertThat(appel.presents()).isOne();
            assertThat(appel.nomDeSalle()).isEqualTo("echange-" + new UUID(8, 8));
            assertThat(appel.identifiant()).isEqualTo(new UUID(8, 8));
            assertThat(appel.fil()).isEqualTo(fil.identifiant());
            assertThat(appel.lancement().avecVideo()).isTrue();
            assertThat(appel.debuteLe()).isEmpty();
            assertThat(appel.termineLe()).isEmpty();
            assertThat(appel.duree()).isEmpty();
            assertThat(appel.invites()).hasSize(2);
        }

        @Test
        @DisplayName("seul, on n'appelle personne; hors du fil, on n'appelle pas; au-delà de 12, ce n'est plus un appel")
        void refuses() {
            Fil seul = Fil.transverse(Essais.creation("inf.gagnon"), "Seule");
            assertThatThrownBy(() -> AppelDeFil.lancer(new AppelDeFil.Lancement(new UUID(8, 8), seul.identifiant(),
                    ICI, "inf.gagnon", apres(1), false), seul)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("personne à appeler");
            assertThatThrownBy(() -> lancer("inf.tiers", 20)).isInstanceOf(RegleMetierViolee.class);
            for (int i = 0; i < 11; i++) {
                fil.inviter(new Fil.Invitation("inf." + i, RoleDansLeFil.MEMBRE, Optional.empty(), "inf.gagnon"),
                        new UUID(9, i), apres(15));
            }
            assertThatThrownBy(() -> lancer("inf.gagnon", 20)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Un appel de groupe réunit au plus 12 personnes.");
            assertThatThrownBy(() -> new AppelDeFil.Lancement(null, new UUID(1, 1), ICI, "a", apres(1), true))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    @DisplayName("Gestes")
    class Gestes {

        @Test
        @DisplayName("la deuxième personne fait commencer l'appel; le dernier qui part le termine")
        void conversation() {
            AppelDeFil appel = lancer("inf.gagnon", 20);

            assertThat(appel.sonnePour("inf.roy", apres(30))).isTrue();
            appel.rejoindre("inf.roy", apres(30));
            assertThat(appel.etat()).isEqualTo(EtatDeLAppelDeFil.EN_COURS);
            assertThat(appel.debuteLe()).contains(apres(30));
            assertThat(appel.duree()).as("dure encore").isEmpty();
            assertThat(appel.sonnePour("inf.roy", apres(31))).isFalse();
            assertThatThrownBy(() -> appel.rejoindre("inf.roy", apres(31))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Vous êtes déjà dans l'appel.");
            appel.quitter("inf.gagnon", apres(60));
            assertThat(appel.etat()).isEqualTo(EtatDeLAppelDeFil.EN_COURS);
            appel.rejoindre("inf.gagnon", apres(70));
            assertThat(appel.debuteLe()).contains(apres(30));
            appel.quitter("inf.gagnon", apres(80));
            appel.quitter("inf.roy", apres(90));
            assertThat(appel.etat()).isEqualTo(EtatDeLAppelDeFil.TERMINE);
            assertThat(appel.duree()).contains(Duration.ofSeconds(60));
            assertThatThrownBy(() -> appel.rejoindre("inf.roy", apres(91))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Cet appel est fini : il ne se rejoint plus.");
        }

        @Test
        @DisplayName("l'appelant qui repart seul laisse un appel manqué; on ne quitte pas un appel où l'on n'est pas")
        void manqueParLAppelant() {
            AppelDeFil appel = lancer("inf.gagnon", 20);

            assertThatThrownBy(() -> appel.quitter("inf.roy", apres(25))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Vous n'êtes pas dans l'appel.");
            assertThatThrownBy(() -> appel.quitter("inf.tiers", apres(25))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Vous n'êtes pas invité à cet appel.");
            appel.quitter("inf.gagnon", apres(30));
            assertThat(appel.etat()).isEqualTo(EtatDeLAppelDeFil.MANQUE);
            assertThat(appel.termineLe()).contains(apres(30));
            assertThat(appel.duree()).isEmpty();
        }

        @Test
        @DisplayName("laisser sonner : seulement à qui l'appel sonne encore")
        void ignorer() {
            AppelDeFil appel = lancer("inf.gagnon", 20);

            assertThatThrownBy(() -> appel.ignorer("inf.gagnon", apres(25))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("sonne encore");
            appel.ignorer("inf.roy", apres(25));
            assertThat(appel.invite("inf.roy")).get().extracting(AppelDeFil.Invite::etat)
                    .isEqualTo(EtatDeLInvite.IGNORE);
            assertThat(appel.sonnePour("inf.roy", apres(26))).isFalse();
            appel.rejoindre("inf.roy", apres(27));
            assertThat(appel.presents()).isEqualTo(2);
        }

        @Test
        @DisplayName("une sonnerie sans réponse expire au délai : l'appel est manqué, ses présents partis")
        void sonnerieExpiree() {
            AppelDeFil appel = lancer("inf.gagnon", 20);
            java.time.Instant echeance = apres(20).plus(AppelDeFil.DELAI_DE_SONNERIE);

            assertThat(appel.sonnePour("inf.roy", apres(10))).as("avant le lancement").isFalse();
            assertThat(appel.expirerSi(echeance.minusSeconds(1))).isFalse();
            assertThat(appel.sonnePour("inf.roy", echeance.minusSeconds(1))).isTrue();
            assertThat(appel.sonnePour("inf.roy", echeance)).isFalse();
            assertThat(appel.expirerSi(echeance)).isTrue();
            assertThat(appel.etat()).isEqualTo(EtatDeLAppelDeFil.MANQUE);
            assertThat(appel.invite("inf.gagnon")).get().extracting(AppelDeFil.Invite::etat)
                    .isEqualTo(EtatDeLInvite.PARTI);
            assertThat(appel.invite("inf.roy")).get().extracting(AppelDeFil.Invite::etat)
                    .isEqualTo(EtatDeLInvite.INVITE);
            assertThat(appel.expirerSi(echeance.plusSeconds(1))).as("une fois").isFalse();
            assertThat(appel.sonnePour("inf.roy", echeance)).isFalse();
        }

        @Test
        @DisplayName("un appel en cours ne sonne plus dans le vide : il reste rejoignable après le délai")
        void enCoursRejoignable() {
            AppelDeFil appel = lancer("inf.gagnon", 20);
            fil.inviter(new Fil.Invitation("inf.tiers", RoleDansLeFil.MEMBRE, Optional.empty(), "inf.gagnon"),
                    new UUID(9, 1), apres(21));
            appel.rejoindre("inf.roy", apres(30));
            java.time.Instant tard = apres(20).plus(AppelDeFil.DELAI_DE_SONNERIE).plusSeconds(60);

            assertThat(appel.expirerSi(tard)).isFalse();
            assertThat(appel.sonnePour("inf.tiers", tard)).as("invité après le lancement").isFalse();
        }

        @Test
        @DisplayName("un appel reconstitué garde son déroulement; une invitée nomme toujours son compte")
        void reconstitue() {
            AppelDeFil.Lancement lancement = new AppelDeFil.Lancement(new UUID(8, 8), fil.identifiant(), ICI,
                    "inf.gagnon", apres(20), false);
            AppelDeFil relu = AppelDeFil.reconstituer(lancement, new AppelDeFil.Deroulement(
                    EtatDeLAppelDeFil.EN_COURS, Optional.of(apres(30)), Optional.empty(), List.of(
                    new AppelDeFil.Invite("inf.gagnon", EtatDeLInvite.PRESENT, Optional.of(apres(20)), null),
                    new AppelDeFil.Invite("inf.roy", EtatDeLInvite.INVITE, null, Optional.empty()))));

            assertThat(relu.sonnePour("inf.roy", apres(500))).isTrue();
            assertThat(relu.lancement()).isEqualTo(lancement);
            assertThatThrownBy(() -> new AppelDeFil.Invite(null, EtatDeLInvite.INVITE, null, null))
                    .isInstanceOf(NullPointerException.class);
        }
    }
}
