package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.demande.ConsulterLesDemandes;
import ca.vinaitsolution.telesoin.application.demande.GererLesDemandes;
import ca.vinaitsolution.telesoin.application.demande.GererLesListesDAttente;
import ca.vinaitsolution.telesoin.application.demande.OrienterLesDemandes;
import ca.vinaitsolution.telesoin.application.demande.VuesDesDemandes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import java.util.Map;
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
 * Demandes de services, orientations et listes d'attente (critères 2.1 à 2.5 du Devis, ADR-0029).
 * Les droits et la portée d'équipe se décident dans les cas d'utilisation; les saisies se valident dans
 * le domaine, qui dit quoi corriger.
 */
@RestController
@RequestMapping("/api/demandes")
public class DemandesController {

    private final GererLesDemandes gerer;
    private final ConsulterLesDemandes consulter;
    private final OrienterLesDemandes orienter;
    private final GererLesListesDAttente listes;
    private final FournisseurContexte fournisseurContexte;

    public DemandesController(GererLesDemandes gerer, ConsulterLesDemandes consulter, OrienterLesDemandes orienter,
                              GererLesListesDAttente listes, FournisseurContexte fournisseurContexte) {
        this.gerer = gerer;
        this.consulter = consulter;
        this.orienter = orienter;
        this.listes = listes;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeTransition(String transition, String motif) {
    }

    public record DemandeAssignation(String intervenant, String motif) {
    }

    public record DemandePriorite(UUID priorite, String motif) {
    }

    public record DemandeEcheance(Instant echeance, String motif) {
    }

    public record DemandeCompletude(String elementsManquants) {
    }

    public record DemandePremiereIntervention(Instant le) {
    }

    /** Une orientation vers une équipe, ou vers un partenaire du répertoire (ADR-0047). */
    public record DemandeOrientation(UUID equipe, UUID partenaire, String motif) {
    }

    public record DemandeReponse(String statut, String motif) {
    }

    public record DemandeCommentaire(String texte) {
    }

    public record DemandeMotif(String motif) {
    }

    @GetMapping
    public Page<VuesDesDemandes.VueDemande> file(HttpServletRequest requete,
                                                 @RequestParam(required = false) String categorie,
                                                 @RequestParam(required = false) UUID service,
                                                 @RequestParam(required = false) String territoire,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "25") int taille) {
        return consulter.file(contexte(requete),
                new ConsulterLesDemandes.FiltreDeLaFile(categorie, service, territoire), new Pagination(page, taille));
    }

    @GetMapping("/compteurs")
    public Map<String, Long> compteurs(HttpServletRequest requete) {
        return consulter.compteurs(contexte(requete));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VuesDesDemandes.VueDemande recevoir(HttpServletRequest requete,
                                               @RequestBody GererLesDemandes.CommandeReception commande) {
        return gerer.recevoir(contexte(requete), commande);
    }

    @GetMapping("/{identifiant}")
    public VuesDesDemandes.VueDetail consulter(HttpServletRequest requete, @PathVariable String identifiant) {
        return consulter.consulter(contexte(requete), identifiant);
    }

    @PostMapping("/{identifiant}/transitions")
    public VuesDesDemandes.VueDemande transiter(HttpServletRequest requete, @PathVariable String identifiant,
                                                @RequestBody DemandeTransition demande) {
        return gerer.transiter(contexte(requete), identifiant, demande.transition(), demande.motif());
    }

    @PostMapping("/{identifiant}/assignation")
    public VuesDesDemandes.VueDemande assigner(HttpServletRequest requete, @PathVariable String identifiant,
                                               @RequestBody DemandeAssignation demande) {
        return gerer.assigner(contexte(requete), identifiant, demande.intervenant(), demande.motif());
    }

    @PostMapping("/{identifiant}/priorite")
    public VuesDesDemandes.VueDemande prioriser(HttpServletRequest requete, @PathVariable String identifiant,
                                                @RequestBody DemandePriorite demande) {
        return gerer.prioriser(contexte(requete), identifiant, demande.priorite(), demande.motif());
    }

    @PostMapping("/{identifiant}/echeance")
    public VuesDesDemandes.VueDemande reporter(HttpServletRequest requete, @PathVariable String identifiant,
                                               @RequestBody DemandeEcheance demande) {
        return gerer.reporter(contexte(requete), identifiant, demande.echeance(), demande.motif());
    }

    @PostMapping("/{identifiant}/completude")
    public VuesDesDemandes.VueDemande completer(HttpServletRequest requete, @PathVariable String identifiant,
                                                @RequestBody DemandeCompletude demande) {
        return gerer.completer(contexte(requete), identifiant, demande.elementsManquants());
    }

    @PostMapping("/{identifiant}/premiere-intervention")
    public VuesDesDemandes.VueDemande declarerPremiereIntervention(HttpServletRequest requete,
                                                                   @PathVariable String identifiant,
                                                                   @RequestBody DemandePremiereIntervention demande) {
        return gerer.declarerPremiereIntervention(contexte(requete), identifiant, demande.le());
    }

    @GetMapping("/{identifiant}/orientations")
    public List<OrienterLesDemandes.VueOrientation> orientations(HttpServletRequest requete,
                                                                 @PathVariable String identifiant) {
        return orienter.deLaDemande(contexte(requete), identifiant);
    }

    @PostMapping("/{identifiant}/orientations")
    @ResponseStatus(HttpStatus.CREATED)
    public OrienterLesDemandes.VueOrientation orienter(HttpServletRequest requete, @PathVariable String identifiant,
                                                       @RequestBody DemandeOrientation demande) {
        if (demande.partenaire() != null) {
            return orienter.orienterVersUnPartenaire(contexte(requete), identifiant, demande.partenaire(),
                    demande.motif());
        }
        return orienter.orienter(contexte(requete), identifiant, demande.equipe(), demande.motif());
    }

    @GetMapping("/orientations/a-repondre")
    public List<OrienterLesDemandes.VueOrientation> aRepondre(HttpServletRequest requete) {
        return orienter.aRepondre(contexte(requete));
    }

    @PostMapping("/orientations/{orientation}/reponse")
    public OrienterLesDemandes.VueOrientation repondre(HttpServletRequest requete, @PathVariable String orientation,
                                                       @RequestBody DemandeReponse demande) {
        return orienter.repondre(contexte(requete), orientation, demande.statut(), demande.motif());
    }

    @PostMapping("/orientations/{orientation}/commentaires")
    public OrienterLesDemandes.VueOrientation commenter(HttpServletRequest requete, @PathVariable String orientation,
                                                        @RequestBody DemandeCommentaire demande) {
        return orienter.commenter(contexte(requete), orientation, demande.texte());
    }

    @PostMapping("/{identifiant}/liste-d-attente")
    @ResponseStatus(HttpStatus.CREATED)
    public GererLesListesDAttente.VueInscription inscrire(HttpServletRequest requete, @PathVariable String identifiant) {
        return listes.inscrire(contexte(requete), identifiant);
    }

    @GetMapping("/listes-d-attente")
    public Page<GererLesListesDAttente.VueInscription> liste(HttpServletRequest requete,
                                                             @RequestParam(required = false) UUID service,
                                                             @RequestParam(defaultValue = "0") int page,
                                                             @RequestParam(defaultValue = "25") int taille) {
        return listes.liste(contexte(requete), service, new Pagination(page, taille));
    }

    @PostMapping("/listes-d-attente/{inscription}/priorite")
    public GererLesListesDAttente.VueInscription changerDePriorite(HttpServletRequest requete,
                                                                   @PathVariable String inscription,
                                                                   @RequestBody DemandePriorite demande) {
        return listes.changerDePriorite(contexte(requete), inscription, demande.priorite(), demande.motif());
    }

    @PostMapping("/listes-d-attente/{inscription}/sortie")
    public GererLesListesDAttente.VueInscription sortir(HttpServletRequest requete, @PathVariable String inscription,
                                                        @RequestBody DemandeMotif demande) {
        return listes.sortir(contexte(requete), inscription, demande.motif());
    }

    @GetMapping("/listes-d-attente/{inscription}/historique")
    public List<GererLesListesDAttente.VueChangement> historique(HttpServletRequest requete,
                                                                 @PathVariable String inscription) {
        return listes.historique(contexte(requete), inscription);
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
