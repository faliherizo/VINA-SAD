package ca.vinaitsolution.telesoin.domain.usager;

import static ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise.COURRIEL;
import static ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise.EN_PERSONNE;
import static ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise.LETTRE;
import static ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise.TEXTO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.MotifDeRefus;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("Remise de l'invitation au portail : deux canaux, jamais le code par courriel (US-644, ADR-0244)")
class RemiseDeLInvitationTest {

    private static String cle(Throwable refus) {
        return ((RemiseDeLInvitationInvalide) refus).motif().map(MotifDeRefus::cle).orElseThrow();
    }

    @Nested
    @DisplayName("les combinaisons admises")
    class Admises {

        @ParameterizedTest(name = "lien {0}, code {1}")
        @CsvSource({"COURRIEL,EN_PERSONNE", "COURRIEL,LETTRE", "COURRIEL,TEXTO", "TEXTO,EN_PERSONNE", "TEXTO,LETTRE",
            "LETTRE,LETTRE", "EN_PERSONNE,EN_PERSONNE"})
        @DisplayName("un lien à distance avec son code ailleurs, ou une remise en main propre qui emporte le code")
        void admise(CanalDeRemise lien, CanalDeRemise code) {
            RemiseDeLInvitation remise = new RemiseDeLInvitation(lien, code);

            assertThat(remise.lien()).isEqualTo(lien);
            assertThat(remise.code()).isEqualTo(code);
            assertThat(remise.precisionAuJournal()).isEqualTo("remise : lien " + lien + ", code " + code);
        }

        @Test
        @DisplayName("le lien par courriel et le code par texto partent tous deux; rien n'est montré au personnel")
        void toutADistance() {
            RemiseDeLInvitation remise = new RemiseDeLInvitation(COURRIEL, TEXTO);

            assertThat(remise.lienEnvoye()).isTrue();
            assertThat(remise.codeEnvoye()).isTrue();
        }

        @Test
        @DisplayName("le lien par texto part; le code se remet en personne")
        void lienSeulADistance() {
            RemiseDeLInvitation remise = new RemiseDeLInvitation(TEXTO, EN_PERSONNE);

            assertThat(remise.lienEnvoye()).isTrue();
            assertThat(remise.codeEnvoye()).isFalse();
        }

        @Test
        @DisplayName("la lettre et l'écran n'envoient rien et n'exigent aucune coordonnée")
        void enMainPropre() {
            for (CanalDeRemise canal : new CanalDeRemise[] {LETTRE, EN_PERSONNE}) {
                RemiseDeLInvitation remise = RemiseDeLInvitation.enMainPropre(canal);

                assertThat(remise).isEqualTo(new RemiseDeLInvitation(canal, canal));
                assertThat(remise.lienEnvoye()).isFalse();
                assertThat(remise.codeEnvoye()).isFalse();
            }
        }
    }

    @Nested
    @DisplayName("les combinaisons refusées")
    class Refusees {

        @Test
        @DisplayName("un canal manquant est refusé")
        void canalManquant() {
            assertThatThrownBy(() -> new RemiseDeLInvitation(null, LETTRE))
                    .satisfies(refus -> assertThat(cle(refus)).isEqualTo(
                            "refus.domaine.usager.remise-canaux-obligatoires"));
            assertThatThrownBy(() -> new RemiseDeLInvitation(COURRIEL, null))
                    .isInstanceOf(RemiseDeLInvitationInvalide.class);
        }

        @ParameterizedTest(name = "lien {0}, code par courriel")
        @CsvSource({"COURRIEL", "TEXTO", "LETTRE", "EN_PERSONNE"})
        @DisplayName("le code ne part jamais par courriel, quel que soit le canal du lien")
        void codeParCourriel(CanalDeRemise lien) {
            assertThatThrownBy(() -> new RemiseDeLInvitation(lien, COURRIEL))
                    .satisfies(refus -> assertThat(cle(refus)).isEqualTo(
                            "refus.domaine.usager.remise-code-jamais-par-courriel"));
        }

        @Test
        @DisplayName("un lien par texto ne laisse pas son code partir par le même texto")
        void memeCanalADistance() {
            assertThatThrownBy(() -> new RemiseDeLInvitation(TEXTO, TEXTO))
                    .satisfies(refus -> assertThat(cle(refus)).isEqualTo(
                            "refus.domaine.usager.remise-code-et-lien-sur-deux-canaux"));
        }

        @ParameterizedTest(name = "lien {0}, code {1}")
        @CsvSource({"LETTRE,EN_PERSONNE", "LETTRE,TEXTO", "EN_PERSONNE,LETTRE", "EN_PERSONNE,TEXTO"})
        @DisplayName("un lien remis en main propre emporte son code par la même remise")
        void mainPropreSepare(CanalDeRemise lien, CanalDeRemise code) {
            assertThatThrownBy(() -> new RemiseDeLInvitation(lien, code))
                    .satisfies(refus -> assertThat(cle(refus)).isEqualTo(
                            "refus.domaine.usager.remise-en-main-propre-emporte-le-code"));
        }
    }

    @Test
    @DisplayName("seuls le courriel et le texto voyagent à distance")
    void canaux() {
        assertThat(COURRIEL.estADistance()).isTrue();
        assertThat(TEXTO.estADistance()).isTrue();
        assertThat(LETTRE.estADistance()).isFalse();
        assertThat(EN_PERSONNE.estADistance()).isFalse();
        assertThat(Optional.of(CanalDeRemise.valueOf("LETTRE"))).contains(LETTRE);
    }
}
