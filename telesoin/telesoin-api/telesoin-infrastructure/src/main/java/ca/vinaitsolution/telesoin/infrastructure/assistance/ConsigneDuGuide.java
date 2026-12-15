package ca.vinaitsolution.telesoin.infrastructure.assistance;

import ca.vinaitsolution.telesoin.domain.assistance.QuestionDUsage;
import ca.vinaitsolution.telesoin.domain.assistance.ReponseDUsage;
import ca.vinaitsolution.telesoin.domain.documentation.SectionDAide;
import ca.vinaitsolution.telesoin.domain.assistance.GuideIndisponible;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import java.util.stream.Collectors;

/** Ce qui est demandé au modèle pour le guide d'usage, et ce qu'on accepte qu'il rende. */
final class ConsigneDuGuide {

    private ConsigneDuGuide() {
    }

    static final String TEXTE = """
            Vous aidez le personnel d'un service québécois de télésoin à se servir de son \
            application. Vous n'êtes pas un soignant et vous ne donnez aucun avis clinique.

            Vous recevez une question et le mode d'emploi de l'application, filtré sur ce que cette \
            personne peut réellement ouvrir. Vous ne connaissez aucun dossier, aucune personne \
            suivie, aucune mesure : rien de tel ne vous est transmis, et vous ne devez rien en \
            supposer.

            Règles impératives :
            1. Vous répondez UNIQUEMENT à partir des sections reçues, et vous nommez dans « sources » \
            les titres exacts de celles que vous employez. Ce que vous savez par ailleurs d'autres \
            logiciels ne vaut pas ici : les écrans, les libellés et les règles de cette \
            application-ci ne sont que dans ces sections.
            2. Si les sections ne permettent pas de répondre, dites-le et mettez « issue » à \
            INTROUVABLE. Ne pas savoir se dit ; inventer un nom d'écran est le seul défaut \
            impardonnable, car la personne le cherchera.
            3. Dès que la question porte sur le SOIN plutôt que sur l'outil — un symptôme, une \
            valeur de mesure, une conduite à tenir, « est-ce grave », « dois-je appeler » — mettez \
            « issue » à HORS_SUJET_CLINIQUE et dites que cela revient au jugement clinique. Vous ne \
            connaissez ni la personne, ni son protocole, ni ses seuils.
            4. Si la question contient le nom, le numéro d'assurance maladie ou tout renseignement \
            sur une personne suivie, n'en tenez aucun compte et ne le répétez jamais dans votre \
            réponse.
            5. Français du Québec, vouvoiement, phrases courtes. Nommez les écrans exactement comme \
            le mode d'emploi les nomme. Pas de mise en forme.
            """;

    /** Structure imposée. Ce qui n'y figure pas ne peut pas être rendu. */
    record ReponseJson(String texte, List<String> sources, String issue) {
    }

    static final String SCHEMA = """
            {
              "type": "object",
              "additionalProperties": false,
              "required": ["texte", "sources", "issue"],
              "properties": {
                "texte": {"type": "string"},
                "sources": {"type": "array", "items": {"type": "string"}},
                "issue": {"type": "string",
                          "enum": ["EXPLIQUEE", "INTROUVABLE", "HORS_SUJET_CLINIQUE"]}
              }
            }
            """;

    static String exposer(QuestionDUsage question) {
        String sections = question.modeDEmploi().isEmpty()
                ? "(aucune section d'aide disponible)"
                : question.modeDEmploi().stream()
                        .map(ConsigneDuGuide::exposerUneSection)
                        .collect(Collectors.joining("\n\n"));

        return """
                Qui pose la question : %s

                Mode d'emploi disponible :
                %s

                Sa question :
                %s
                """.formatted(question.metierDemandeur(), sections, question.question());
    }

    private static String exposerUneSection(SectionDAide section) {
        return "## %s (pour : %s)\n%s".formatted(section.titre(), section.pourQui(),
                section.contenu());
    }

    /**
     * Traduit la structure rendue en objet du domaine.
     *
     * <p>Une réponse qui enfreint les invariants est <strong>refusée, non corrigée</strong> :
     * corriger reviendrait à afficher sous la signature du modèle un texte qu'il n'a pas produit.
     * Une issue inconnue est traitée comme « introuvable » — c'est la seule des trois qui n'affirme
     * rien.
     *
     * <p>Une source absente du mode d'emploi transmis fait refuser toute la réponse : la consigne l'interdit, mais
     * les petits modèles en inventent, et la personne chercherait une section qui n'existe pas (US-651).
     */
    static ReponseDUsage versDomaine(ReponseJson rendue, QuestionDUsage question) {
        try {
            ReponseDUsage.Issue issue = lireLIssue(rendue.issue());
            return switch (issue) {
                case EXPLIQUEE -> ReponseDUsage.expliquee(rendue.texte(), sourcesConnues(rendue, question));
                case INTROUVABLE -> ReponseDUsage.introuvable(rendue.texte());
                case HORS_SUJET_CLINIQUE -> ReponseDUsage.horsSujetClinique(rendue.texte());
            };
        } catch (RegleMetierViolee refus) {
            throw new GuideIndisponible(
                    "La réponse rendue ne respecte pas les règles de la plateforme : "
                            + refus.getMessage(), refus);
        }
    }

    private static List<String> sourcesConnues(ReponseJson rendue, QuestionDUsage question) {
        List<String> citees = rendue.sources() == null ? List.of() : rendue.sources();
        List<String> titres = question.modeDEmploi().stream().map(SectionDAide::titre).toList();
        if (!citees.stream().allMatch(source -> source != null && titres.contains(source))) {
            // Sans recopier le titre inventé : c'est du texte du modèle, et ce message va au journal.
            throw new GuideIndisponible("Le guide distant cite une section absente du mode d'emploi.");
        }
        return citees;
    }

    private static ReponseDUsage.Issue lireLIssue(String rendue) {
        try {
            return ReponseDUsage.Issue.valueOf(rendue);
        } catch (IllegalArgumentException | NullPointerException inconnue) {
            return ReponseDUsage.Issue.INTROUVABLE;
        }
    }
}
