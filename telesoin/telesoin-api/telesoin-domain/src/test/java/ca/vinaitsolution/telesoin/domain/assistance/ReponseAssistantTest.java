package ca.vinaitsolution.telesoin.domain.assistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Ce qu'un assistant a le droit de rendre.
 *
 * <p>La sûreté de cette fonction ne tient pas à la prudence du texte engendré — un modèle est
 * toujours capable d'écrire une phrase rassurante — mais à la forme que le type autorise. Deux
 * issues, et le reste est refusé à la construction.
 */
@DisplayName("Réponse de l'assistant")
class ReponseAssistantTest {

    @Test
    @DisplayName("répondre sans citer sa source est refusé")
    void reponseSansSource() {
        /*
         * La règle centrale. Un assistant qui répond de mémoire répond avec ce qu'un modèle a lu
         * ailleurs, sur d'autres personnes. La question porte sur *ce* dossier ; la réponse doit
         * venir de *ce* dossier, et pouvoir être retrouvée par qui la relit.
         */
        assertThatThrownBy(() -> new ReponseAssistant("Votre tension est normale.", List.of(),
                false, null, null))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("nommer ce sur quoi elle s'appuie");
    }

    @Test
    @DisplayName("orienter sans dire pourquoi est refusé")
    void orientationSansMotif() {
        // Sans motif, la personne croit qu'on l'éconduit — et elle n'écrira pas à l'équipe.
        assertThatThrownBy(() -> ReponseAssistant.versLEquipe("Je préfère que votre équipe réponde.",
                "  ", "message"))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("dit toujours pourquoi");
    }

    @Test
    @DisplayName("un motif d'orientation sans orientation se contredit")
    void motifSansOrientation() {
        assertThatThrownBy(() -> new ReponseAssistant("Votre prochaine mesure est à 8 h.",
                List.of("vos mesures attendues"), false, "hors de mon champ", null))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("se contredit");
    }

    @Test
    @DisplayName("une réponse vide ou démesurée est refusée")
    void texteInacceptable() {
        assertThatThrownBy(() -> ReponseAssistant.appuyee("  ", List.of("source")))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> ReponseAssistant.appuyee(
                "a".repeat(ReponseAssistant.LONGUEUR_MAXIMALE + 1), List.of("source")))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("ne serait pas lue");
    }

    @Test
    @DisplayName("une réponse appuyée porte ses sources et n'oriente pas")
    void reponseAppuyee() {
        ReponseAssistant reponse = ReponseAssistant.appuyee(
                "Votre prochaine mesure de saturation est prévue à 8 h.",
                List.of("vos mesures attendues"));

        assertThat(reponse.orienteVersLEquipe()).isFalse();
        assertThat(reponse.sources()).containsExactly("vos mesures attendues");
        assertThat(reponse.motifDOrientation()).isNull();
        assertThat(reponse.messageProposeALEquipe()).isNull();
    }

    @Test
    @DisplayName("une orientation propose déjà le message à envoyer")
    void orientationAvecMessage() {
        /*
         * Le message proposé n'est pas un ornement : une personne qui vient de formuler sa question
         * n'a pas envie de la réécrire pour l'équipe. La lui faire retaper est le moment précis où
         * elle renonce — et une question sur un essoufflement qui ne part jamais est exactement
         * celle qu'il fallait recevoir.
         */
        ReponseAssistant reponse = ReponseAssistant.versLEquipe(
                "Cette question demande l'avis de votre équipe.",
                "porte sur un symptôme",
                "Je suis essoufflée depuis hier soir, même au repos.");

        assertThat(reponse.orienteVersLEquipe()).isTrue();
        assertThat(reponse.sources()).isEmpty();
        assertThat(reponse.messageProposeALEquipe()).contains("essoufflée");
    }

    @Test
    @DisplayName("une liste de sources absente vaut liste vide, non erreur technique")
    void sourcesAbsentes() {
        // Un adaptateur qui omet le champ doit se voir refuser pour la bonne raison — « sans
        // source » — et non échouer sur un pointeur nul, qui enverrait chercher un défaut ailleurs.
        assertThatThrownBy(() -> new ReponseAssistant("Texte.", null, false, null, null))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("nommer ce sur quoi elle s'appuie");

        assertThat(new ReponseAssistant("Texte.", null, true, "motif", "message").sources())
                .isEmpty();
    }

    @Test
    @DisplayName("un texte nul est refusé comme un texte vide")
    void texteNul() {
        assertThatThrownBy(() -> new ReponseAssistant(null, List.of("source"), false, null, null))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("porte toujours un texte");
    }

    @Test
    @DisplayName("un motif nul et un motif vide sont refusés de la même façon")
    void motifNul() {
        assertThatThrownBy(() -> new ReponseAssistant("Texte.", List.of(), true, null, "message"))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("dit toujours pourquoi");
    }

    @Test
    @DisplayName("un motif vide sur une réponse appuyée ne la contredit pas")
    void motifVideTolere() {
        // Distinguer « nul » de « chaîne vide » ferait échouer un adaptateur qui rend l'un pour
        // l'autre, sur une différence qui n'en est pas une pour le lecteur.
        assertThat(new ReponseAssistant("Texte.", List.of("source"), false, "  ", null)
                .orienteVersLEquipe()).isFalse();
    }

    @Test
    @DisplayName("les sources rendues ne se modifient pas depuis l'extérieur")
    void sourcesImmuables() {
        // Une réponse est une pièce du dossier : la laisser mutable permettrait d'en changer la
        // provenance après coup, ce qui vide la citation de son sens.
        List<String> sources = new ArrayList<>(List.of("vos mesures attendues"));
        ReponseAssistant reponse = ReponseAssistant.appuyee("Texte.", sources);

        sources.add("ajoutée après coup");

        assertThat(reponse.sources()).containsExactly("vos mesures attendues");
        assertThatThrownBy(() -> reponse.sources().add("autre"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("une indisponibilité porte sa cause, pour que le journal la retrouve")
    void indisponibiliteAvecCause() {
        /*
         * Deux formes, et la seconde compte : sans la cause, le journal d'exploitation ne porte que
         * « l'assistant n'a pas répondu », et personne ne sait s'il s'agit d'un quota, d'un réseau
         * ou d'un contrat rompu — trois pannes qui n'appellent pas le même geste.
         */
        Exception racine = new IllegalStateException("connexion rompue");

        assertThat(new AssistanceIndisponible("service absent").getMessage())
                .isEqualTo("service absent");
        assertThat(new AssistanceIndisponible("service absent", racine))
                .hasMessage("service absent")
                .hasCause(racine);
    }
}
