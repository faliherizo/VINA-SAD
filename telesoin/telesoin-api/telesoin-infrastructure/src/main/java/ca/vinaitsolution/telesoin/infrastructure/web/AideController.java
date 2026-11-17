package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.assistance.PoserUneQuestionDUsage;
import ca.vinaitsolution.telesoin.domain.assistance.DepotAide;
import ca.vinaitsolution.telesoin.domain.assistance.SectionDAide;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Mode d'emploi de l'application, et guide qui répond à partir de lui.
 *
 * <p>Deux adresses pour une seule source. L'écran d'aide lit la première, le guide répond depuis la
 * seconde, et les deux tirent du même corpus : c'est la raison d'être de ce contrôleur. Le mode
 * d'emploi vivait auparavant dans le composant qui l'affiche ; un guide qui aurait eu sa propre
 * copie aurait fini par affirmer des choses que l'aide ne disait plus, sans que rien ne le signale.
 *
 * <p>Sous « /api/aide » et non sous « /api/assistant/… » : ce guide ne porte sur aucun dossier. Le
 * ranger avec l'assistant du domicile aurait laissé croire qu'il en lit un.
 */
@RestController
@RequestMapping("/api/aide")
public class AideController {

    private final DepotAide depotAide;
    private final PoserUneQuestionDUsage poserUneQuestionDUsage;
    private final FournisseurContexte fournisseurContexte;

    public AideController(DepotAide depotAide, PoserUneQuestionDUsage poserUneQuestionDUsage,
                          FournisseurContexte fournisseurContexte) {
        this.depotAide = depotAide;
        this.poserUneQuestionDUsage = poserUneQuestionDUsage;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Ce que l'écran d'aide affiche. Les rôles voyagent : l'écran met en tête ceux de son métier. */
    public record VueSection(String titre, String pourQui, List<String> roles, String contenu) {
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

    @GetMapping
    public List<VueSection> modeDEmploi() {
        return depotAide.sections().stream().map(AideController::exposer).toList();
    }

    @PostMapping("/questions")
    public PoserUneQuestionDUsage.VueReponseDUsage poser(HttpServletRequest requete,
                                                         @Valid @RequestBody Demande demande) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        return poserUneQuestionDUsage.executer(contexte, demande.question());
    }

    private static VueSection exposer(SectionDAide section) {
        return new VueSection(section.titre(), section.pourQui(),
                section.roles().stream().map(Enum::name).toList(), section.contenu());
    }
}
