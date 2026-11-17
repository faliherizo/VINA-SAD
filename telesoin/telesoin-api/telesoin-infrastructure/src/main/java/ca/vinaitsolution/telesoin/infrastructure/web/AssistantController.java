package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.assistance.PoserUneQuestion;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Assistant conversationnel du domicile — section 10.6 de l'avis.
 *
 * <p>Sous « /api/assistant/usagers/{id} » et non « /api/assistant » : la question porte toujours
 * sur un dossier, et c'est ce dossier qui décide de qui peut la poser. Une adresse sans usager
 * aurait laissé croire à un assistant général, qu'il n'est pas.
 *
 * <p>Aucune conservation de conversation. Chaque question est indépendante, et c'est un choix : un
 * fil de discussion conservé deviendrait un second dossier, hors du dossier, que personne ne
 * relirait et que rien n'obligerait à respecter les règles du premier. Ce qui mérite d'être gardé
 * part à l'équipe par la messagerie, où il est daté, imputé et lu.
 */
@RestController
@RequestMapping("/api/assistant")
public class AssistantController {

    private final PoserUneQuestion poserUneQuestion;
    private final FournisseurContexte fournisseurContexte;

    public AssistantController(PoserUneQuestion poserUneQuestion,
                               FournisseurContexte fournisseurContexte) {
        this.poserUneQuestion = poserUneQuestion;
        this.fournisseurContexte = fournisseurContexte;
    }

    /**
     * Demande.
     *
     * <p>La borne de longueur est redite ici, alors que le domaine la porte déjà : validée à la
     * frontière, une question démesurée est refusée avant d'atteindre un modèle qu'elle aurait fait
     * payer. Le domaine reste seul juge de la règle ; cette annotation ne fait qu'éviter le trajet.
     */
    public record Demande(@NotBlank @Size(max = 500) String question) {
    }

    @PostMapping("/usagers/{identifiantUsager}/questions")
    public PoserUneQuestion.VueReponse poser(HttpServletRequest requete,
                                             @PathVariable UUID identifiantUsager,
                                             @Valid @RequestBody Demande demande) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        return poserUneQuestion.executer(contexte, new IdentifiantUsager(identifiantUsager),
                demande.question());
    }
}
