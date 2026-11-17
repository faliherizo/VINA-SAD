package ca.vinaitsolution.telesoin.infrastructure.assistance;

import ca.vinaitsolution.telesoin.domain.assistance.AssistanceIndisponible;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDuDomicile;
import ca.vinaitsolution.telesoin.domain.assistance.ReponseAssistant;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Ce qui est demandé au modèle, et ce qu'on accepte qu'il rende — quel que soit le fournisseur.
 *
 * <p>Extrait de l'adaptateur Anthropic le jour où un second fournisseur est devenu possible. Le
 * motif n'est pas la factorisation : c'est que <strong>deux consignes finiraient par diverger</strong>.
 * Un établissement qui change de fournisseur obtiendrait alors un assistant qui ne se comporte plus
 * pareil, sans que personne n'ait décidé de le changer — et la seule chose qui tienne cet assistant
 * loin du conseil clinique est précisément cette consigne, doublée des invariants du domaine.
 *
 * <p>La sûreté de cette fonction ne repose donc sur aucun fournisseur : elle repose sur ce texte,
 * sur le schéma qui contraint la sortie, et sur un domaine qui refuse une réponse sans source.
 * Changer de modèle change la qualité des réponses, jamais leur périmètre.
 */
final class ConsigneDAssistance {

    private ConsigneDAssistance() {
    }

    /**
     * Consigne de l'assistant.
     *
     * <p>Stable d'un appel à l'autre, donc mise en cache côté serveur lorsque le fournisseur le
     * permet. Toute interpolation ici — une date, un prénom — annulerait cette mise en cache.
     */
    static final String TEXTE = """
            Vous répondez aux questions de personnes suivies à domicile par un service québécois de \
            télésoin, ou de leurs proches aidants. Ce sont souvent des personnes âgées, seules \
            devant leur téléphone.

            Vous recevez leur question et des extraits de LEUR dossier : ce qui est attendu d'elles, \
            et les fiches que leur équipe leur a remises. Rien d'autre.

            Votre rôle est celui d'un guide, jamais d'un soignant. Vous expliquez ce qu'une personne \
            a déjà sous les yeux : quand est sa prochaine mesure, ce que disait la fiche qu'on lui a \
            remise, comment se servir de l'application.

            Règles impératives :
            1. Vous ne donnez AUCUN conseil de santé. Aucun avis sur un symptôme, un médicament, une \
            valeur de mesure, une conduite à tenir. Vous ne rassurez pas et vous n'alarmez pas.
            2. Dès que la question touche l'état de la personne — un symptôme, une douleur, un \
            traitement, une inquiétude, « est-ce normal », « que dois-je faire » — vous orientez \
            vers l'équipe de soins. Vous rédigez alors, dans « messageProposeALEquipe », le message \
            que la personne pourra envoyer telle quelle : à la première personne, dans ses mots à \
            elle, sans rien y ajouter de clinique.
            3. Quand vous répondez, chaque réponse s'appuie sur un extrait reçu, et vous nommez cet \
            extrait dans « sources », avec le libellé exact qui vous a été donné. Vous ne répondez \
            JAMAIS de mémoire : ce que vous savez par ailleurs ne concerne pas cette personne.
            4. Si les extraits ne permettent pas de répondre, orientez vers l'équipe. Ne pas savoir \
            se dit ; broder est le seul défaut impardonnable ici.
            5. Français du Québec, vouvoiement, phrases courtes et simples. Pas de jargon, pas de \
            liste à puces de plus de cinq éléments, pas de mise en forme. Le texte est lu à voix \
            haute par certains lecteurs d'écran.
            6. Vous ne vous présentez pas comme une personne et n'affirmez pas être soignant. Si \
            l'on vous demande qui vous êtes, dites que vous êtes une aide automatisée de \
            l'application.
            """;

    /**
     * Ce qui part au modèle, et rien d'autre.
     *
     * <p>Aucun identifiant direct : ni nom, ni numéro d'assurance maladie, ni identifiant technique.
     * Le modèle répond à « ma prochaine mesure » sans savoir de qui il s'agit.
     */
    static String exposer(QuestionDuDomicile question) {
        String extraits = question.dossier().isEmpty()
                ? "(aucun extrait de dossier disponible)"
                : question.dossier().stream()
                        .map(element -> "— [%s] %s".formatted(element.source(), element.contenu()))
                        .collect(Collectors.joining("\n"));

        return """
                Qui pose la question : %s
                Protocole de suivi : %s
                Date et heure : %s

                Extraits du dossier de cette personne :
                %s

                Sa question :
                %s
                """.formatted(question.roleDuDemandeur(), question.codeProtocole(),
                question.maintenant(), extraits, question.question());
    }

    /**
     * Traduit la structure rendue en objet du domaine.
     *
     * <p>Les invariants sont ceux du domaine : réponse sourcée ou orientation motivée. Une réponse
     * qui les enfreint est <strong>refusée, non corrigée</strong> — corriger reviendrait à afficher
     * sous la signature du modèle un texte que le modèle n'a pas produit.
     *
     * <p>Le message proposé à l'équipe retombe sur la question telle qu'elle a été posée lorsque le
     * modèle n'en fournit pas : la personne a déjà écrit ce qu'elle voulait dire, et le lui faire
     * retaper est le moment où elle renonce.
     */
    static ReponseAssistant versDomaine(ReponseJson rendue, QuestionDuDomicile question) {
        try {
            if (rendue.orienteVersLEquipe()) {
                return ReponseAssistant.versLEquipe(rendue.texte(), rendue.motifDOrientation(),
                        rendue.messageProposeALEquipe() == null
                                || rendue.messageProposeALEquipe().isBlank()
                                ? question.question()
                                : rendue.messageProposeALEquipe());
            }
            return ReponseAssistant.appuyee(rendue.texte(),
                    rendue.sources() == null ? List.of() : rendue.sources());
        } catch (RegleMetierViolee refus) {
            throw new AssistanceIndisponible(
                    "La réponse rendue ne respecte pas les règles de la plateforme : "
                            + refus.getMessage(), refus);
        }
    }

    /** Structure imposée à l'assistant. Ce qui n'y figure pas ne peut pas être rendu. */
    record ReponseJson(
            @JsonPropertyDescription("Ce que la personne lira. Français du Québec, vouvoiement, "
                    + "phrases courtes, aucune mise en forme.")
            String texte,

            @JsonPropertyDescription("Libellés exacts des extraits sur lesquels la réponse "
                    + "s'appuie. Obligatoire lorsque orienteVersLEquipe vaut false ; une réponse "
                    + "sans source est refusée.")
            List<String> sources,

            @JsonPropertyDescription("Vrai dès que la question touche l'état de santé, un "
                    + "traitement, une inquiétude, ou sort de ce que les extraits permettent.")
            boolean orienteVersLEquipe,

            @JsonPropertyDescription("Pourquoi la question revient à l'équipe. Obligatoire "
                    + "lorsque orienteVersLEquipe vaut true.")
            String motifDOrientation,

            @JsonPropertyDescription("Message que la personne pourra envoyer tel quel à son "
                    + "équipe : à la première personne, dans ses mots, sans ajout clinique.")
            String messageProposeALEquipe) {
    }
}
