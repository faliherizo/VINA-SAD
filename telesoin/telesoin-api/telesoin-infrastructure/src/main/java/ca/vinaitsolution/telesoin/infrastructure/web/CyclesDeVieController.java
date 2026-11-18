package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.cyclevie.GererLesCyclesDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.EtatDuCycle;
import ca.vinaitsolution.telesoin.domain.cyclevie.TransitionDuCycle;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Administration des cycles de vie par l'établissement (DYN-08). */
@RestController
@RequestMapping("/api/administration/cycles-de-vie")
public class CyclesDeVieController {

    private final GererLesCyclesDeVie gerer;
    private final FournisseurContexte fournisseurContexte;

    public CyclesDeVieController(GererLesCyclesDeVie gerer, FournisseurContexte fournisseurContexte) {
        this.gerer = gerer;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandePublication(@NotBlank String etatInitial, @NotNull List<EtatDuCycle> etats,
                                     @NotNull List<TransitionDuCycle> transitions) {
    }

    @GetMapping
    public List<String> objets(HttpServletRequest requete) {
        return gerer.objets(fournisseurContexte.depuis(requete));
    }

    /* Déclarée avant « /{objet} » par lisibilité; Spring préfère de toute façon le chemin littéral. */
    @GetMapping("/permissions-exigibles")
    public List<String> permissionsExigibles(HttpServletRequest requete) {
        return gerer.permissionsExigibles(fournisseurContexte.depuis(requete));
    }

    @GetMapping("/{objet}")
    public GererLesCyclesDeVie.VueObjet consulter(HttpServletRequest requete, @PathVariable String objet) {
        return gerer.consulter(fournisseurContexte.depuis(requete), objet);
    }

    @PostMapping("/{objet}/versions")
    @ResponseStatus(HttpStatus.CREATED)
    public DefinitionDeCycleDeVie publier(HttpServletRequest requete, @PathVariable String objet,
                                          @Valid @RequestBody DemandePublication demande) {
        return gerer.publier(fournisseurContexte.depuis(requete), objet,
                new DefinitionDeCycleDeVie.Contenu(demande.etatInitial(), demande.etats(), demande.transitions()));
    }
}
