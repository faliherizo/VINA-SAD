package ca.vinaitsolution.telesoin.infrastructure.assistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.assistance.QuestionDuDomicile;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDuDomicile.ElementDuDossier;
import ca.vinaitsolution.telesoin.domain.assistance.ReponseAssistant;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Assistant local.
 *
 * <p>Ce qui est éprouvé ici n'est pas la qualité de ses réponses — il en donne peu — mais son
 * <strong>tri</strong> : ce qu'il accepte de traiter, et ce qu'il envoie à l'équipe. Un tri trop
 * généreux fait répondre une machine à une question clinique ; un tri trop strict fait attendre une
 * personne pour un horaire qu'elle avait sous les yeux. Le premier défaut est incomparablement plus
 * grave, et le réglage l'assume.
 */
@DisplayName("Assistant local")
class AssistantLocalTest {

    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");
    private final AssistantLocal assistant = new AssistantLocal();

    private static QuestionDuDomicile question(String texte, ElementDuDossier... dossier) {
        return new QuestionDuDomicile(texte, "MPOC-STD", "la personne suivie elle-même",
                List.of(dossier), MAINTENANT);
    }

    @Test
    @DisplayName("il ne fait rien sortir du parc, et le déclare")
    void neSortRien() {
        // Déclaré par l'assistant lui-même : c'est contre cette déclaration que le consentement de
        // l'usager est évalué, et non contre la configuration.
        assertThat(assistant.transmetHorsDuParc()).isFalse();
        assertThat(assistant.signature()).contains("aucune donnée transmise hors du parc");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Je suis essoufflée depuis hier soir",
            "j ai mal a la poitrine",
            "Est-ce que je dois arrêter mon médicament ?",
            "j'ai des vertiges ce matin",
            "Est-ce que c'est grave ?",
            "que faire si ça continue",
            "Je suis inquiete pour mon coeur",
    })
    @DisplayName("toute question qui touche à l'état de la personne part à l'équipe")
    void triClinique(String posee) {
        /*
         * Le déséquilibre commande de trop orienter plutôt que trop peu : orienter une question
         * qu'on aurait pu traiter coûte une attente ; répondre soi-même à une question clinique
         * coûte potentiellement beaucoup plus.
         */
        ReponseAssistant reponse = assistant.repondre(question(posee));

        assertThat(reponse.orienteVersLEquipe()).as("« %s »", posee).isTrue();
        assertThat(reponse.motifDOrientation()).isNotBlank();
        assertThat(reponse.messageProposeALEquipe())
                .as("le message est déjà rédigé : la faire retaper est le moment où elle renonce")
                .isEqualTo(posee);
    }

    @Test
    @DisplayName("les accents manquants ne font pas échapper un symptôme au tri")
    void triSansAccents() {
        /*
         * Une personne âgée qui écrit au clavier d'un téléphone met rarement les accents. C'est le
         * genre de détail dont dépend, ici, le fait qu'un essoufflement parvienne ou non à
         * l'équipe.
         */
        assertThat(assistant.repondre(question("je suis essoufflee")).orienteVersLEquipe()).isTrue();
        assertThat(assistant.repondre(question("j ai de la fievre")).orienteVersLEquipe()).isTrue();
    }

    @Test
    @DisplayName("une question mêlant horaire et symptôme part quand même à l'équipe")
    void leSymptomeLEmporte() {
        /*
         * « Dois-je quand même prendre ma mesure, je suis essoufflée ? » Répondre d'abord sur
         * l'horaire ferait passer le symptôme à la trappe, alors que c'est lui qui compte.
         */
        ReponseAssistant reponse = assistant.repondre(question(
                "Quand est ma prochaine mesure ? Je suis essoufflée depuis ce matin",
                new ElementDuDossier("vos mesures attendues", "Saturation, attendue à 8 h")));

        assertThat(reponse.orienteVersLEquipe()).isTrue();
    }

    @Test
    @DisplayName("il répond sur l'horaire depuis le dossier, en citant sa source")
    void horaireRepondu() {
        ReponseAssistant reponse = assistant.repondre(question(
                "Quand est ma prochaine mesure ?",
                new ElementDuDossier("vos mesures attendues", "Saturation en oxygène, attendue à 8 h"),
                new ElementDuDossier("vos mesures attendues", "Poids, attendu à 9 h")));

        assertThat(reponse.orienteVersLEquipe()).isFalse();
        assertThat(reponse.texte()).contains("Saturation en oxygène").contains("Poids");
        assertThat(reponse.sources()).containsExactly("vos mesures attendues");
    }

    @Test
    @DisplayName("sans rien d'attendu, il le dit plutôt que de se taire")
    void rienDAttendu() {
        // « Aucune réponse » se lit comme une panne. Dire qu'il n'y a rien à faire est une réponse.
        ReponseAssistant reponse = assistant.repondre(question("Ai-je quelque chose à faire aujourd'hui ?"));

        assertThat(reponse.orienteVersLEquipe()).isFalse();
        assertThat(reponse.texte()).contains("Rien n'est attendu");
    }

    @Test
    @DisplayName("il renvoie à la fiche remise, sans en réciter le contenu")
    void ficheCitee() {
        /*
         * Citer plutôt que réciter. Le contenu d'une fiche est mis en forme dans l'écran prévu
         * pour lui ; le recracher dans une bulle de conversation le rend illisible, et surtout
         * illisible *différemment* de ce que l'équipe a validé.
         */
        ReponseAssistant reponse = assistant.repondre(question(
                "Où est la fiche qu'on m'a donnée ?",
                new ElementDuDossier("la fiche « Mieux respirer au quotidien » qui vous a été remise",
                        "Contenu détaillé de la fiche…")));

        assertThat(reponse.orienteVersLEquipe()).isFalse();
        assertThat(reponse.texte()).contains("Mieux respirer au quotidien").contains("Mes fiches");
        assertThat(reponse.texte()).doesNotContain("Contenu détaillé");
    }

    @Test
    @DisplayName("une question sur une fiche, sans fiche remise, part à l'équipe")
    void ficheAbsente() {
        // Inventer une fiche qui n'existe pas serait le pire des deux maux : la personne la
        // chercherait dans un onglet vide et conclurait que l'application a perdu son document.
        ReponseAssistant reponse = assistant.repondre(question("Où est ma fiche ?"));

        assertThat(reponse.orienteVersLEquipe()).isTrue();
    }

    @Test
    @DisplayName("ce qu'il ne comprend pas part à l'équipe, en le disant")
    void inconnuOriente() {
        // Broder sur ce qu'il n'a pas compris serait le seul vrai défaut de cette implantation.
        ReponseAssistant reponse = assistant.repondre(question("Quel temps fera-t-il demain ?"));

        assertThat(reponse.orienteVersLEquipe()).isTrue();
        assertThat(reponse.texte()).contains("plutôt que de vous répondre de travers");
    }
}
