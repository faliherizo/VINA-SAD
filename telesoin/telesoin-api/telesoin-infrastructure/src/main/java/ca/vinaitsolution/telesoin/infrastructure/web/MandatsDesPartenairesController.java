package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.partenaire.SuivreLesMandatsDesPartenaires;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueMandat;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Le suivi par l'établissement des mandats confiés aux partenaires : messages, signalements à prendre en charge,
 * fin d'un mandat (critères 8.4 et 8.5 du Devis, ADR-0047). Portée d'équipe dans le cas d'utilisation.
 */
@RestController
@RequestMapping("/api/mandats-partenaires")
public class MandatsDesPartenairesController {

    private final SuivreLesMandatsDesPartenaires suivi;
    private final FournisseurContexte fournisseurContexte;

    public MandatsDesPartenairesController(SuivreLesMandatsDesPartenaires suivi,
                                           FournisseurContexte fournisseurContexte) {
        this.suivi = suivi;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeTexte(String texte) {
    }

    public record DemandeMotif(String motif) {
    }

    public record DemandeSuite(String suite) {
    }

    @GetMapping
    public List<VueMandat> mandats(HttpServletRequest requete) {
        return suivi.mandats(contexte(requete));
    }

    @PostMapping("/{mandat}/messages")
    public VueMandat ecrire(HttpServletRequest requete, @PathVariable String mandat, @RequestBody DemandeTexte demande) {
        return suivi.ecrire(contexte(requete), mandat, demande.texte());
    }

    @PostMapping("/{mandat}/fin")
    public VueMandat terminer(HttpServletRequest requete, @PathVariable String mandat,
                              @RequestBody DemandeMotif demande) {
        return suivi.terminer(contexte(requete), mandat, demande.motif());
    }

    @PostMapping("/signalements/{signalement}/prise-en-charge")
    public VueMandat prendreEnCharge(HttpServletRequest requete, @PathVariable String signalement,
                                     @RequestBody DemandeSuite demande) {
        return suivi.prendreEnCharge(contexte(requete), signalement, demande.suite());
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
