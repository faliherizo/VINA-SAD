package ca.vinaitsolution.telesoin.domain.assistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.assistance.QuestionDuDomicile.ElementDuDossier;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Ce qui est transmis à l'assistant, et surtout ce qui ne l'est pas. */
@DisplayName("Question posée depuis le domicile")
class QuestionDuDomicileTest {

    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    @Test
    @DisplayName("une question vide ou démesurée est refusée, en disant quoi faire")
    void questionInacceptable() {
        assertThatThrownBy(() -> new QuestionDuDomicile("  ", "MPOC", "USAGER", List.of(), MAINTENANT))
                .isInstanceOf(RegleMetierViolee.class);

        // Au-delà, ce n'est plus une question mais un récit : l'équipe le lira mieux qu'un modèle,
        // et le refus le dit plutôt que de laisser croire à une panne.
        assertThatThrownBy(() -> new QuestionDuDomicile(
                "a".repeat(QuestionDuDomicile.LONGUEUR_MAXIMALE + 1), "MPOC", "USAGER",
                List.of(), MAINTENANT))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("adressez-la plutôt à votre équipe");
    }

    @Test
    @DisplayName("la question est débarrassée de ses espaces, non rejetée pour eux")
    void questionNormalisee() {
        assertThat(new QuestionDuDomicile("  Quand est ma prochaine mesure ?  ", "MPOC", "USAGER",
                List.of(), MAINTENANT).question())
                .isEqualTo("Quand est ma prochaine mesure ?");
    }

    @Test
    @DisplayName("un élément du dossier porte toujours sa source et son contenu")
    void elementComplet() {
        // La source est ce que la réponse citera : elle doit se reconnaître à l'écran, sinon citer
        // ne sert à rien.
        assertThatThrownBy(() -> new ElementDuDossier(null, "contenu"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ElementDuDossier("source", "  "))
                .isInstanceOf(RegleMetierViolee.class);

        assertThat(new ElementDuDossier("vos mesures attendues", "saturation à 8 h").source())
                .isEqualTo("vos mesures attendues");
    }

    @Test
    @DisplayName("le dossier transmis est figé : l'adaptateur ne peut pas l'élargir")
    void dossierImmuable() {
        /*
         * Le périmètre de ce qui sort de la plateforme doit se lire dans un seul endroit — la
         * couche application qui assemble. Un adaptateur capable d'ajouter à la liste qu'il reçoit
         * déplacerait cette décision hors de vue.
         */
        List<ElementDuDossier> elements =
                new ArrayList<>(List.of(new ElementDuDossier("vos mesures", "88 %")));
        QuestionDuDomicile posee = new QuestionDuDomicile("Et alors ?", "MPOC", "USAGER",
                elements, MAINTENANT);

        elements.add(new ElementDuDossier("ajouté après coup", "x"));

        assertThat(posee.dossier()).hasSize(1);
        assertThatThrownBy(() -> posee.dossier().add(new ElementDuDossier("s", "c")))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("un dossier absent vaut dossier vide, non erreur")
    void dossierAbsent() {
        // Une personne peut poser une question le jour de son inscription, avant toute mesure.
        assertThat(new QuestionDuDomicile("Comment ça marche ?", "MPOC", "USAGER", null, MAINTENANT)
                .dossier()).isEmpty();
    }

    @Test
    @DisplayName("une question nulle est refusée comme une question vide")
    void questionNulle() {
        assertThatThrownBy(() -> new QuestionDuDomicile(null, "MPOC", "USAGER", List.of(), MAINTENANT))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("obligatoire");
    }

    @Test
    @DisplayName("une source ou un contenu vides sont refusés comme des absents")
    void elementVide() {
        assertThatThrownBy(() -> new ElementDuDossier("  ", "contenu"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ElementDuDossier("source", null))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("l'instant est obligatoire : sans lui, « demain » ne veut rien dire")
    void instantObligatoire() {
        assertThatThrownBy(() -> new QuestionDuDomicile("Quand ?", "MPOC", "USAGER", List.of(), null))
                .isInstanceOf(RegleMetierViolee.class);
    }
}
