package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.partenaire.ConsulterLHistoriqueDesEchanges;
import ca.vinaitsolution.telesoin.application.partenaire.ConsulterLHistoriqueDesEchanges.VueHistoriqueDesEchanges;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * L'historique des échanges avec les partenaires, par demande (critères 8.2 et 8.4, addenda 2, Q21, US-599) : lu par
 * l'établissement depuis la demande, et par le partenaire depuis une orientation reçue. Permission, portée d'équipe,
 * partenaire rattaché et consentement décident dans le cas d'utilisation.
 */
@RestController
public class HistoriqueDesEchangesController {

    private final ConsulterLHistoriqueDesEchanges historique;
    private final FournisseurContexte fournisseurContexte;

    public HistoriqueDesEchangesController(ConsulterLHistoriqueDesEchanges historique,
                                           FournisseurContexte fournisseurContexte) {
        this.historique = historique;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping("/api/mandats-partenaires/demandes/{demande}/historique")
    public VueHistoriqueDesEchanges deLaDemande(HttpServletRequest requete, @PathVariable String demande) {
        return historique.deLaDemande(fournisseurContexte.depuis(requete), demande);
    }

    @GetMapping("/api/portail-partenaire/orientations/{orientation}/historique")
    public VueHistoriqueDesEchanges auPortail(HttpServletRequest requete, @PathVariable String orientation) {
        return historique.auPortail(fournisseurContexte.depuis(requete), orientation);
    }
}
