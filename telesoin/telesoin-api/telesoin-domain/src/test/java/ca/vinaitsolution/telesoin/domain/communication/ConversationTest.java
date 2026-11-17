package ca.vinaitsolution.telesoin.domain.communication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Invariantes du fil vu depuis le compte de celui qui le consulte.
 *
 * <p>L'aperçu est ce qui décide si l'on ouvre le fil ou non : il est lu bien plus souvent que les
 * messages eux-mêmes. Deux façons de le rater, éprouvées ici :
 *
 * <ul>
 *   <li>couper au caractère près — « votre saturation est de 8… » se lit comme une valeur tronquée,
 *       et une valeur tronquée sur un écran de télésuivi se lit comme une valeur inquiétante ;</li>
 *   <li>laisser passer les retours de ligne du message d'origine, qui font tenir un aperçu sur
 *       quatre lignes et repoussent les fils suivants hors de l'écran.</li>
 * </ul>
 */
class ConversationTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final Instant MAINTENANT = Instant.parse("2026-08-20T14:30:00Z");

    private static Conversation avecApercu(String apercu) {
        return new Conversation(USAGER, 0, MAINTENANT, "louise.tremblay", apercu);
    }

    @Nested
    @DisplayName("Ce qu'une conversation refuse d'être")
    class Invariantes {

        @Test
        @DisplayName("elle porte toujours son usager")
        void exigeLUsager() {
            assertThatThrownBy(() -> new Conversation(null, 0, MAINTENANT, "a", "b"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("porte toujours son usager");
        }

        @Test
        @DisplayName("un compte de non-lus négatif est un défaut de calcul, pas une donnée")
        void refuseUnCompteNegatif() {
            assertThatThrownBy(() -> new Conversation(USAGER, -1, MAINTENANT, "a", "b"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("jamais négatif");
        }

        @Test
        @DisplayName("zéro non-lu est licite : un fil lu reste un fil")
        void accepteZero() {
            assertThat(new Conversation(USAGER, 0, MAINTENANT, "a", "b").aDuNonLu()).isFalse();
        }

        @Test
        @DisplayName("aDuNonLu distingue le fil qui appelle une lecture")
        void signaleLeNonLu() {
            assertThat(new Conversation(USAGER, 3, MAINTENANT, "a", "b").aDuNonLu()).isTrue();
        }
    }

    @Nested
    @DisplayName("L'aperçu")
    class Apercu {

        @Test
        @DisplayName("un fil sans message n'a pas d'aperçu — et n'en invente pas")
        void toleLAbsence() {
            assertThat(avecApercu(null).apercu()).isNull();
        }

        @Test
        @DisplayName("un message court passe intact")
        void laissePasserLeCourt() {
            assertThat(avecApercu("Oui, 71,4 kg ce matin.").apercu()).isEqualTo("Oui, 71,4 kg ce matin.");
        }

        @Test
        @DisplayName("les retours de ligne et les espaces multiples sont ramenés à une espace")
        void normaliseLesBlancs() {
            assertThat(avecApercu("  Bonjour,\n\n  avez-vous   pu\tvous peser ?  ").apercu())
                    .isEqualTo("Bonjour, avez-vous pu vous peser ?");
        }

        @Test
        @DisplayName("un message exactement à la limite n'est pas coupé")
        void neCoupePasALaLimite() {
            String limite = "a".repeat(Conversation.LONGUEUR_DE_L_APERCU);
            assertThat(avecApercu(limite).apercu()).isEqualTo(limite).doesNotContain("…");
        }

        @Test
        @DisplayName("au-delà, la coupure tombe sur un mot entier")
        void coupeSurUnMot() {
            String longMessage = "Bonjour madame Tremblay, votre saturation est de 88 pour cent "
                    + "depuis trois jours et nous aimerions en discuter avec vous aujourd'hui même.";

            String apercu = avecApercu(longMessage).apercu();

            assertThat(apercu).hasSizeLessThanOrEqualTo(Conversation.LONGUEUR_DE_L_APERCU + 1);
            assertThat(apercu).endsWith("…");
            // Le caractère qui précède les points de suspension termine un mot : c'est toute la
            // différence entre « ... de 88 pour cent… » et « ... de 8… ».
            assertThat(apercu.charAt(apercu.length() - 2)).isNotEqualTo(' ');
            assertThat(longMessage).startsWith(apercu.substring(0, apercu.length() - 1));
        }

        @Test
        @DisplayName("un mot unique et interminable est coupé net plutôt que réduit à rien")
        void coupeNetFauteDEspace() {
            // Sans le garde-fou, la dernière espace se trouve au caractère 3 et l'aperçu se
            // réduirait à « Le… » — moins informatif qu'une coupure franche.
            String colle = "Le " + "x".repeat(300);

            String apercu = avecApercu(colle).apercu();

            assertThat(apercu).hasSize(Conversation.LONGUEUR_DE_L_APERCU + 1);
            assertThat(apercu).startsWith("Le xxx").endsWith("…");
        }

        @Test
        @DisplayName("une espace juste après la limite ne laisse pas d'espace avant les points")
        void neLaissePasDEspaceAvantLesPoints() {
            String message = "m".repeat(Conversation.LONGUEUR_DE_L_APERCU - 1) + " suite du message";

            assertThat(avecApercu(message).apercu())
                    .isEqualTo("m".repeat(Conversation.LONGUEUR_DE_L_APERCU - 1) + "…");
        }
    }
}
