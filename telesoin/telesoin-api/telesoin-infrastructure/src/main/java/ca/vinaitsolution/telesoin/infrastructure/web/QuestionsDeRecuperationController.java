package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.identite.GererLesQuestionsDeRecuperation;
import ca.vinaitsolution.telesoin.domain.identite.QuestionsDeRecuperation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Questions de récupération : les siennes, et la vérification de celles d'autrui.
 *
 * <p>Aucune adresse ne rend une réponse, ni un indice sur une réponse. Les énoncés eux-mêmes ne
 * sortent pas de l'administration de l'établissement : écrits par la personne, ils sont parfois
 * révélateurs — « le prénom de ma sœur » — et n'ont rien à faire devant un visiteur.
 *
 * <p>Il n'existe volontairement <strong>aucune adresse publique</strong>. Une page qui présenterait
 * les questions d'un compte à qui saisit son identifiant dirait à n'importe qui si ce compte
 * existe, et lui montrerait au passage ce que la personne a rédigé. La récupération passe donc par
 * l'administration, qui lit les questions à la personne — au téléphone, en la reconnaissant.
 */
@RestController
@RequestMapping("/api/questions-de-recuperation")
public class QuestionsDeRecuperationController {

    private final GererLesQuestionsDeRecuperation gererLesQuestions;
    private final FournisseurContexte fournisseurContexte;

    public QuestionsDeRecuperationController(GererLesQuestionsDeRecuperation gererLesQuestions,
                                             FournisseurContexte fournisseurContexte) {
        this.gererLesQuestions = gererLesQuestions;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record Redaction(@NotBlank String enonce, @NotBlank String reponse) {
    }

    public record DemandeRedaction(@NotEmpty List<@Valid Redaction> questions) {
    }

    public record DemandeVerification(@NotEmpty List<String> reponses) {
    }

    @GetMapping
    public GererLesQuestionsDeRecuperation.EtatDesQuestions etat(HttpServletRequest requete) {
        return gererLesQuestions.etat(contexte(requete));
    }

    @PutMapping
    public void definir(HttpServletRequest requete, @Valid @RequestBody DemandeRedaction demande) {
        gererLesQuestions.definir(contexte(requete), demande.questions().stream()
                .map(question -> new QuestionsDeRecuperation.Redaction(question.enonce(),
                        question.reponse()))
                .toList());
    }

    @DeleteMapping
    public void retirer(HttpServletRequest requete) {
        gererLesQuestions.retirer(contexte(requete));
    }

    @GetMapping("/comptes/{identifiantCompte}")
    public GererLesQuestionsDeRecuperation.EnoncesDuCompte enonces(
            HttpServletRequest requete, @PathVariable String identifiantCompte) {
        return gererLesQuestions.enoncesPour(contexte(requete), identifiantCompte);
    }

    /**
     * Vérifie les réponses données par la personne, généralement au téléphone.
     *
     * <p>Rend un verdict, et rien d'autre : aucun mot de passe n'est réinitialisé, aucun second
     * facteur désarmé. Ces gestes restent ceux de l'administration — une connaissance partagée ne
     * doit jamais suffire à ouvrir un compte.
     */
    @PostMapping("/comptes/{identifiantCompte}/verification")
    public Map<String, Boolean> verifier(HttpServletRequest requete,
                                         @PathVariable String identifiantCompte,
                                         @Valid @RequestBody DemandeVerification demande) {
        return Map.of("concordent", gererLesQuestions.verifier(contexte(requete),
                identifiantCompte, demande.reponses()));
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
