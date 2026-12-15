package ca.vinaitsolution.telesoin.infrastructure.assistance;

import ca.vinaitsolution.telesoin.domain.assistance.GuideDeLApplication;
import ca.vinaitsolution.telesoin.domain.assistance.GuideIndisponible;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDUsage;
import ca.vinaitsolution.telesoin.domain.assistance.ReponseDUsage;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.util.RawValue;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/**
 * Guide d'usage confié à un modèle de langage, par le protocole ouvert de conversation.
 *
 * <p>Même adaptateur pour tous les fournisseurs — OpenAI, Azure OpenAI en région canadienne,
 * Mistral, un fournisseur souverain québécois, ou un modèle installé sur les serveurs de
 * l'établissement. Seule l'adresse change.
 *
 * <p><strong>Ce guide est le traitement le moins sensible de la plateforme</strong>, et cela mérite
 * d'être dit : ce qui part au modèle est le mode d'emploi — une documentation — et une question sur
 * l'outil. Aucun dossier ne peut le suivre, la structure qui porte la question n'ayant aucun champ
 * où en mettre.
 *
 * <p>Le risque résiduel tient à la question elle-même : quelqu'un peut y écrire un nom. Trois
 * réponses, aucune parfaite seule — la consigne l'interdit et interdit de le répéter, l'écran le
 * dit avant la saisie, et le moteur local reste le défaut.
 */
public class GuideOuvert implements GuideDeLApplication {

    private static final int JETONS_MAXIMUM = 1500;

    private final RestClient client;
    private final ObjectMapper lecteur;
    private final String modele;
    private final String fournisseur;
    private final boolean horsDuParc;

    public GuideOuvert(RestClient client, ObjectMapper lecteur, String modele, String fournisseur,
                       boolean horsDuParc) {
        this.client = client;
        this.lecteur = lecteur;
        this.modele = modele;
        this.fournisseur = fournisseur;
        this.horsDuParc = horsDuParc;
    }

    @Override
    public String signature() {
        return "Guide de l'application — modèle %s (%s), consigne VINA TÉLÉSOIN v1"
                .formatted(modele, fournisseur);
    }

    @Override
    public boolean transmetHorsDuParc() {
        return horsDuParc;
    }

    /** Un modèle de langage, hébergé ou non par l'établissement : de l'IA (ADR-0020). */
    @Override
    public boolean estFondeSurUnModele() {
        return true;
    }

    @Override
    public ReponseDUsage repondre(QuestionDUsage question) {
        return TriDesQuestionsDeSoin.refuser(question).orElseGet(() -> interroger(question));
    }

    private ReponseDUsage interroger(QuestionDUsage question) {
        Map<String, Object> demande = Map.of(
                "model", modele,
                "max_tokens", JETONS_MAXIMUM,
                // Un mode d'emploi n'a rien à gagner à être reformulé différemment d'une fois sur
                // l'autre : deux personnes posant la même question doivent lire la même chose.
                "temperature", 0,
                "messages", List.of(
                        Map.of("role", "system", "content", ConsigneDuGuide.TEXTE),
                        Map.of("role", "user", "content", ConsigneDuGuide.exposer(question))),
                "response_format", Map.of(
                        "type", "json_schema",
                        "json_schema", Map.of(
                                "name", "reponse_guide",
                                "strict", true,
                                // Transmis tel quel : relire à chaque question une constante
                                // du code ne vérifiait rien que les essais ne vérifient déjà.
                                "schema", new RawValue(ConsigneDuGuide.SCHEMA))));

        String corps;
        try {
            corps = client.post()
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(demande)
                    .retrieve()
                    .body(String.class);
        } catch (RuntimeException erreur) {
            throw new GuideIndisponible(
                    "Le guide distant n'a pas répondu : " + erreur.getClass().getSimpleName(),
                    erreur);
        }

        return ConsigneDuGuide.versDomaine(extraire(corps), question);
    }

    private ConsigneDuGuide.ReponseJson extraire(String corps) {
        try {
            JsonNode contenu = lecteur.readTree(corps)
                    .path("choices").path(0).path("message").path("content");
            if (contenu.isMissingNode() || !contenu.isTextual() || contenu.asText().isBlank()) {
                throw new GuideIndisponible("Le guide distant n'a produit aucune réponse.");
            }
            return lecteur.readValue(contenu.asText(), ConsigneDuGuide.ReponseJson.class);
        } catch (GuideIndisponible connue) {
            throw connue;
        } catch (Exception erreur) {
            throw new GuideIndisponible("La réponse du guide distant est illisible.", erreur);
        }
    }
}
