package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.partenaire.PortailDuPartenaire;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VuePortail;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Le portail du partenaire : avis, demandes orientées à accepter ou refuser, mandats, messages et signalements
 * (critères 2.4, 8.2, 8.4, 8.5 et 8.6 du Devis, ADR-0047). Le partenaire de la personne, ses mandats et le
 * consentement de l'usager sont vérifiés dans le cas d'utilisation.
 */
@RestController
@RequestMapping("/api/portail-partenaire")
public class PortailPartenaireController {

    private final PortailDuPartenaire portail;
    private final FournisseurContexte fournisseurContexte;

    public PortailPartenaireController(PortailDuPartenaire portail, FournisseurContexte fournisseurContexte) {
        this.portail = portail;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeReponse(String statut, String motif) {
    }

    public record DemandeTexte(String texte) {
    }

    public record DemandeSignalement(UUID nature, String description) {
    }

    @GetMapping
    public VuePortail consulter(HttpServletRequest requete) {
        return portail.consulter(contexte(requete));
    }

    @PostMapping("/orientations/{orientation}/reponse")
    public VuePortail repondre(HttpServletRequest requete, @PathVariable String orientation,
                               @RequestBody DemandeReponse demande) {
        return portail.repondre(contexte(requete), orientation, demande.statut(), demande.motif());
    }

    @PostMapping("/orientations/{orientation}/commentaires")
    public VuePortail commenter(HttpServletRequest requete, @PathVariable String orientation,
                                @RequestBody DemandeTexte demande) {
        return portail.commenter(contexte(requete), orientation, demande.texte());
    }

    @PostMapping("/mandats/{mandat}/messages")
    public VuePortail ecrire(HttpServletRequest requete, @PathVariable String mandat,
                             @RequestBody DemandeTexte demande) {
        return portail.ecrire(contexte(requete), mandat, demande.texte());
    }

    @PostMapping("/mandats/{mandat}/signalements")
    @ResponseStatus(HttpStatus.CREATED)
    public VuePortail signaler(HttpServletRequest requete, @PathVariable String mandat,
                               @RequestBody DemandeSignalement demande) {
        return portail.signaler(contexte(requete), mandat, demande.nature(), demande.description());
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
