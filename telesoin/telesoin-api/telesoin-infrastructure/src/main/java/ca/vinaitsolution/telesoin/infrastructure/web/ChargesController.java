package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.charge.ConsulterLaChargeDeCas;
import ca.vinaitsolution.telesoin.application.charge.ConsulterLaChargeDeTravail;
import ca.vinaitsolution.telesoin.application.charge.GererLesAttributionsDeCas;
import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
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
 * Charges de travail et charges de cas (critères 5.9 et 5.10 du Devis, ADR-0045). Les droits et la portée
 * d'équipe se décident dans les cas d'utilisation; les saisies se valident dans le domaine, qui dit quoi
 * corriger (422). Les jours sont ceux du calendrier de l'établissement.
 */
@RestController
@RequestMapping("/api/charges")
public class ChargesController {

    private final ConsulterLaChargeDeTravail travail;
    private final ConsulterLaChargeDeCas cas;
    private final GererLesAttributionsDeCas attributions;
    private final FournisseurContexte fournisseurContexte;

    public ChargesController(ConsulterLaChargeDeTravail travail, ConsulterLaChargeDeCas cas,
                             GererLesAttributionsDeCas attributions, FournisseurContexte fournisseurContexte) {
        this.travail = travail;
        this.cas = cas;
        this.attributions = attributions;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Planifié contre réalisé d'une équipe et de ses intervenants, sur une période d'au plus 92 jours. */
    @GetMapping("/travail")
    public VuesDesCharges.VueChargeDeTravail travail(HttpServletRequest requete,
                                                     @RequestParam(required = false) UUID equipe,
                                                     @RequestParam(required = false)
                                                     @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
                                                     @RequestParam(required = false)
                                                     @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
                                                     @RequestParam(required = false) String territoire,
                                                     @RequestParam(required = false) UUID mode) {
        return travail.consulter(contexte(requete), new ConsulterLaChargeDeTravail.Filtres(equipe, du, au, territoire,
                mode));
    }

    /** La charge de cas d'aujourd'hui, par intervenant puis par territoire et programme. */
    @GetMapping("/cas")
    public VuesDesCharges.VueChargeDeCas cas(HttpServletRequest requete,
                                             @RequestParam(required = false) String territoire,
                                             @RequestParam(required = false) UUID programme) {
        return cas.consulter(contexte(requete), territoire, programme);
    }

    @GetMapping("/cas/usagers/{usager}")
    public VuesDesCharges.VueAttributionsDeLUsager usager(HttpServletRequest requete, @PathVariable String usager) {
        return attributions.deLUsager(contexte(requete), usager);
    }

    @PostMapping("/cas/attributions")
    @ResponseStatus(HttpStatus.CREATED)
    public VuesDesCharges.VueAttributionsDeLUsager attribuer(HttpServletRequest requete,
                                                             @RequestBody GererLesAttributionsDeCas.CommandeAttribution
                                                                     commande) {
        return attributions.attribuer(contexte(requete), commande);
    }

    @PostMapping("/cas/attributions/{attribution}/fin")
    public VuesDesCharges.VueAttributionsDeLUsager terminer(HttpServletRequest requete,
                                                            @PathVariable String attribution,
                                                            @RequestBody GererLesAttributionsDeCas.CommandeFin commande) {
        return attributions.terminer(contexte(requete), attribution, commande);
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
