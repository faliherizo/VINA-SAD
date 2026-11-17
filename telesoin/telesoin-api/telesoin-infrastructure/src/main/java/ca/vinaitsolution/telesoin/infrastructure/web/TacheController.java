package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.tache.GererLesTaches;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.tache.DepotTaches;
import ca.vinaitsolution.telesoin.domain.tache.EtatTache;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tâches de suivi (section 8 de l'avis).
 *
 * <p>Aucun DELETE : une tâche s'annule avec un motif (AD-25). Une tâche qui disparaît sans trace
 * laisse l'équipe sans moyen de savoir si le travail a été fait, écarté, ou perdu.
 */
@RestController
@RequestMapping("/api/taches")
public class TacheController {

    private final GererLesTaches gererLesTaches;
    private final FournisseurContexte fournisseurContexte;

    public TacheController(GererLesTaches gererLesTaches, FournisseurContexte fournisseurContexte) {
        this.gererLesTaches = gererLesTaches;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeOuverture(@NotNull UUID usager, @NotBlank String libelle,
                                   @NotNull Instant echeance, String assigneA, OrigineTache origine,
                                   UUID faitDeclencheur) {
    }

    public record DemandeAnnulation(@NotBlank String motif) {
    }

    public record DemandeReassignation(@NotBlank String assigneA) {
    }

    @GetMapping
    public Page<GererLesTaches.VueTache> file(
            HttpServletRequest requete,
            @RequestParam(required = false) EtatTache etat,
            @RequestParam(required = false) UUID usager,
            @RequestParam(required = false) String assigneA,
            @RequestParam(required = false, defaultValue = "false") boolean enRetard,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer taille) {

        var critere = new DepotTaches.CritereTaches(etat,
                usager == null ? null : new IdentifiantUsager(usager), assigneA, enRetard);
        return gererLesTaches.file(contexte(requete), critere, Pagination.de(page, taille));
    }

    @GetMapping("/compteurs")
    public DepotTaches.CompteursTaches compteurs(HttpServletRequest requete) {
        return gererLesTaches.compteurs(contexte(requete));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse ouvrir(HttpServletRequest requete,
                                                @Valid @RequestBody DemandeOuverture demande) {
        String identifiant = gererLesTaches.ouvrir(contexte(requete),
                new GererLesTaches.CommandeOuverture(new IdentifiantUsager(demande.usager()),
                        demande.libelle(), demande.echeance(), demande.assigneA(),
                        demande.origine(), demande.faitDeclencheur()));
        return new EspaceUsagerController.Accuse(identifiant, "Tâche ouverte.");
    }

    @PostMapping("/{identifiant}/demarrage")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void demarrer(HttpServletRequest requete, @PathVariable String identifiant) {
        gererLesTaches.demarrer(contexte(requete), identifiant);
    }

    @PostMapping("/{identifiant}/achevement")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void terminer(HttpServletRequest requete, @PathVariable String identifiant) {
        gererLesTaches.terminer(contexte(requete), identifiant);
    }

    @PostMapping("/{identifiant}/annulation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void annuler(HttpServletRequest requete, @PathVariable String identifiant,
                        @Valid @RequestBody DemandeAnnulation demande) {
        gererLesTaches.annuler(contexte(requete), identifiant, demande.motif());
    }

    @PostMapping("/{identifiant}/reassignation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reassigner(HttpServletRequest requete, @PathVariable String identifiant,
                           @Valid @RequestBody DemandeReassignation demande) {
        gererLesTaches.reassigner(contexte(requete), identifiant, demande.assigneA());
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
