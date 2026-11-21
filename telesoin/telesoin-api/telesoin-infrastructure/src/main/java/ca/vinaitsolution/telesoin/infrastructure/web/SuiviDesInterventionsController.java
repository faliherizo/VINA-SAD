package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.servicerendu.SuivreLesInterventions;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDuSuiviDesInterventions.VueSuiviDesInterventions;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Suivi des interventions d'une équipe (critères 5.6 et 3.5 du Devis, ADR-0051). Les droits et la portée
 * d'équipe se décident dans le cas d'utilisation; une période ou un état invalides disent quoi corriger (422).
 */
@RestController
@RequestMapping("/api/services-rendus/suivi-des-interventions")
public class SuiviDesInterventionsController {

    private final SuivreLesInterventions suivre;
    private final FournisseurContexte fournisseurContexte;

    public SuiviDesInterventionsController(SuivreLesInterventions suivre, FournisseurContexte fournisseurContexte) {
        this.suivre = suivre;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Les interventions de l'équipe sur une période d'au plus 92 jours, avec leur état et le décompte par état. */
    @GetMapping
    public VueSuiviDesInterventions suivre(HttpServletRequest requete,
                                           @RequestParam(required = false) UUID equipe,
                                           @RequestParam(required = false)
                                           @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
                                           @RequestParam(required = false)
                                           @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
                                           @RequestParam(required = false) String etat,
                                           @RequestParam(required = false) String intervenant) {
        return suivre.consulter(fournisseurContexte.depuis(requete),
                new SuivreLesInterventions.Filtres(equipe, du, au, etat, intervenant));
    }
}
