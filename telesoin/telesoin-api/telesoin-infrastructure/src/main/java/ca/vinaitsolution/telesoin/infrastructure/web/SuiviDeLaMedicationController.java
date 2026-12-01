package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.sante.ConsignerUnSuiviDeLaMedication;
import ca.vinaitsolution.telesoin.application.sante.ConsignerUneAdministration;
import ca.vinaitsolution.telesoin.application.sante.ConsulterLeSuiviDeLaMedication;
import ca.vinaitsolution.telesoin.application.sante.VueDuSuiviDeLaMedication;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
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
 * Médication en SAD d'un usager (addenda 1, Q40; ADR-0176) : lire les administrations consignées et le suivi
 * infirmier, consigner une administration (prévue, donnée, non donnée, ou son addendum) et un suivi (adhésion, effets,
 * réaction, intervention et suites). Aucun point d'entrée ne valide, ne prépare ni ne distribue un médicament : le
 * circuit pharmaceutique est hors périmètre. Les droits, la portée d'équipe et le champ d'exercice sont décidés dans
 * les cas d'utilisation; la saisie se valide dans le domaine, qui dit quoi corriger.
 */
@RestController
@RequestMapping("/api/usagers/{identifiantUsager}/sante/suivi-de-la-medication")
public class SuiviDeLaMedicationController {

    private final ConsulterLeSuiviDeLaMedication consultation;
    private final ConsignerUneAdministration administration;
    private final ConsignerUnSuiviDeLaMedication suivi;
    private final FournisseurContexte fournisseurContexte;

    public SuiviDeLaMedicationController(ConsulterLeSuiviDeLaMedication consultation,
                                         ConsignerUneAdministration administration,
                                         ConsignerUnSuiviDeLaMedication suivi,
                                         FournisseurContexte fournisseurContexte) {
        this.consultation = consultation;
        this.administration = administration;
        this.suivi = suivi;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping
    public VueDuSuiviDeLaMedication consulter(HttpServletRequest requete, @PathVariable UUID identifiantUsager) {
        return consultation.lire(fournisseurContexte.depuis(requete), new IdentifiantUsager(identifiantUsager));
    }

    @PostMapping("/administrations")
    @ResponseStatus(HttpStatus.CREATED)
    public VueDuSuiviDeLaMedication administrer(HttpServletRequest requete, @PathVariable UUID identifiantUsager,
                                                @RequestBody ConsignerUneAdministration.CommandeAdministration commande) {
        return administration.consigner(fournisseurContexte.depuis(requete), new IdentifiantUsager(identifiantUsager),
                commande);
    }

    @PostMapping("/observations")
    @ResponseStatus(HttpStatus.CREATED)
    public VueDuSuiviDeLaMedication observer(HttpServletRequest requete, @PathVariable UUID identifiantUsager,
                                             @RequestBody ConsignerUnSuiviDeLaMedication.CommandeSuivi commande) {
        return suivi.consigner(fournisseurContexte.depuis(requete), new IdentifiantUsager(identifiantUsager), commande);
    }
}
