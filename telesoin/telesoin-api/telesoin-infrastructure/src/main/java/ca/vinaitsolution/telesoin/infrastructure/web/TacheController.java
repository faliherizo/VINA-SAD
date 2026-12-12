package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.tache.GererLesTaches;
import ca.vinaitsolution.telesoin.application.tache.PorteursConnusDesTaches;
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
import java.time.LocalDateTime;
import java.util.List;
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
    private final PorteursConnusDesTaches porteurs;
    private final FournisseurContexte fournisseurContexte;

    public TacheController(GererLesTaches gererLesTaches, PorteursConnusDesTaches porteurs,
                           FournisseurContexte fournisseurContexte) {
        this.gererLesTaches = gererLesTaches;
        this.porteurs = porteurs;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeOuverture(@NotNull UUID usager, @NotBlank String libelle,
                                   @NotNull Instant echeance, String assigneA, OrigineTache origine,
                                   UUID faitDeclencheur) {
    }

    /**
     * Le motif, quand la transition en exige un, et la réalisation, quand elle achève la tâche (Devis
     * 5.7); le domaine tranche.
     */
    public record DemandeTransition(String motif, DemandeRealisation realisation) {
    }

    /**
     * La note de réalisation : le constat, la durée réelle en minutes si elle a été notée, et la date et
     * l'heure de la réalisation au fuseau de l'établissement — « à l'instant » si elles sont absentes.
     */
    public record DemandeRealisation(String constat, Integer dureeEnMinutes, LocalDateTime realiseeLe) {

        GererLesTaches.Realisation versCommande() {
            return new GererLesTaches.Realisation(constat, dureeEnMinutes, realiseeLe);
        }
    }

    /**
     * L'intervenant à qui confier la tâche — absent pour la rendre à son équipe — et le motif, que
     * l'établissement exige ou non ({@code motifDeReassignationExige} sur chaque ligne de la file);
     * le domaine tranche, comme pour une transition.
     */
    public record DemandeReassignation(String assigneA, String motif) {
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

    /**
     * Les personnes à qui confier une tâche, dès trois caractères saisis : seulement celles qui gèrent les tâches
     * dans l'établissement — ni l'usager ni son proche (ADR-0203).
     */
    @GetMapping("/porteurs")
    public List<PorteursConnusDesTaches.PorteurPropose> porteurs(HttpServletRequest requete,
                                                                 @RequestParam(required = false) String saisie) {
        return porteurs.chercher(contexte(requete), saisie);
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

    /**
     * DYN-08 : emprunte une transition du cycle de vie retenu par la tâche. Celle qui l'achève porte sa
     * note de réalisation (Devis 5.7, ADR-0052).
     */
    @PostMapping("/{identifiant}/transitions/{transition}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void transiter(HttpServletRequest requete, @PathVariable String identifiant,
                          @PathVariable String transition, @RequestBody(required = false) DemandeTransition demande) {
        gererLesTaches.transiter(contexte(requete), identifiant, demande == null
                ? new GererLesTaches.Passage(transition, null)
                : new GererLesTaches.Passage(transition, demande.motif(),
                        demande.realisation() == null ? null : demande.realisation().versCommande()));
    }

    /** DYN-08 : chaque pas de la tâche, dans l'ordre, motif compris. */
    @GetMapping("/{identifiant}/historique")
    public GererLesTaches.VueHistorique historique(HttpServletRequest requete, @PathVariable String identifiant) {
        return gererLesTaches.historique(contexte(requete), identifiant);
    }

    /** US-632 : la personne a ouvert la tâche; la pastille « Tâches » de ses écrans en compte une de moins à voir. */
    @PostMapping("/{identifiant}/consultation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void consulter(HttpServletRequest requete, @PathVariable String identifiant) {
        gererLesTaches.consulter(contexte(requete), identifiant);
    }

    /** Devis 2.7, 5.5 : réassignation tracée à l'historique de la tâche et au journal. */
    @PostMapping("/{identifiant}/reassignation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reassigner(HttpServletRequest requete, @PathVariable String identifiant,
                           @RequestBody DemandeReassignation demande) {
        gererLesTaches.reassigner(contexte(requete), identifiant,
                new GererLesTaches.Reassignation(demande.assigneA(), demande.motif()));
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
