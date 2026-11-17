package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.securite.ConsulterLeRegistreDeSecurite;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDOuverture;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDObservation;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDeComplement;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDeCompteRendu;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDeMesure;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDePreuve;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDeRapport;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDeSignalement;
import ca.vinaitsolution.telesoin.application.securite.DetecterLesEvenementsDeSecurite;
import ca.vinaitsolution.telesoin.application.securite.QualifierLesDetections;
import ca.vinaitsolution.telesoin.application.securite.QualifierLesDetections.DemandeDeQualification;
import ca.vinaitsolution.telesoin.application.securite.TenirLeRegistreDeSecurite;
import ca.vinaitsolution.telesoin.application.securite.VueDetection;
import ca.vinaitsolution.telesoin.application.securite.VueEvenementDeSecurite;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * FONC-S08 (Contrat 10.23.05) — registre des événements de sécurité et détections.
 *
 * <p>L'exploitation le tient sous {@code /api/exploitation} (réservé au super-administrateur par la
 * sécurité, et par chaque cas d'utilisation); l'établissement le consulte et y ajoute ses observations
 * sous {@code /api/evenements-de-securite}, la permission décidant dans le cas d'utilisation.
 */
@RestController
public class EvenementsDeSecuriteController {

    private static final String REGISTRE = "/api/exploitation/etablissements/{code}/evenements-de-securite";
    private static final String EVENEMENT = REGISTRE + "/{evenement}";

    private final TenirLeRegistreDeSecurite tenir;
    private final ConsulterLeRegistreDeSecurite consulter;
    private final DetecterLesEvenementsDeSecurite detecter;
    private final QualifierLesDetections qualifier;
    private final FournisseurContexte contexte;

    public EvenementsDeSecuriteController(TenirLeRegistreDeSecurite tenir, ConsulterLeRegistreDeSecurite consulter,
                                          DetecterLesEvenementsDeSecurite detecter, QualifierLesDetections qualifier,
                                          FournisseurContexte contexte) {
        this.tenir = tenir;
        this.consulter = consulter;
        this.detecter = detecter;
        this.qualifier = qualifier;
        this.contexte = contexte;
    }

    @GetMapping("/api/exploitation/evenements-de-securite")
    public List<VueEvenementDeSecurite> registre(HttpServletRequest requete) {
        return consulter.pourLExploitation(contexte.depuis(requete));
    }

    @PostMapping(REGISTRE)
    @ResponseStatus(HttpStatus.CREATED)
    public VueEvenementDeSecurite ouvrir(HttpServletRequest requete, @PathVariable String code,
                                         @RequestBody DemandeDOuverture demande) {
        return tenir.ouvrir(contexte.depuis(requete), code, demande);
    }

    @PostMapping(EVENEMENT + "/signalement")
    public VueEvenementDeSecurite signaler(HttpServletRequest requete, @PathVariable String code,
                                           @PathVariable UUID evenement, @RequestBody DemandeDeSignalement demande) {
        return tenir.signaler(contexte.depuis(requete), code, evenement, demande);
    }

    @PostMapping(EVENEMENT + "/mesures")
    public VueEvenementDeSecurite consignerUneMesure(HttpServletRequest requete, @PathVariable String code,
                                                     @PathVariable UUID evenement, @RequestBody DemandeDeMesure demande) {
        return tenir.consignerUneMesure(contexte.depuis(requete), code, evenement, demande);
    }

    @PostMapping(EVENEMENT + "/comptes-rendus")
    public VueEvenementDeSecurite rendreCompte(HttpServletRequest requete, @PathVariable String code,
                                               @PathVariable UUID evenement,
                                               @RequestBody DemandeDeCompteRendu demande) {
        return tenir.rendreCompte(contexte.depuis(requete), code, evenement, demande);
    }

    @PostMapping(EVENEMENT + "/preuves")
    public VueEvenementDeSecurite consignerUnePreuve(HttpServletRequest requete, @PathVariable String code,
                                                     @PathVariable UUID evenement, @RequestBody DemandeDePreuve demande) {
        return tenir.consignerUnePreuve(contexte.depuis(requete), code, evenement, demande);
    }

    @PostMapping(EVENEMENT + "/complements")
    public VueEvenementDeSecurite completer(HttpServletRequest requete, @PathVariable String code,
                                            @PathVariable UUID evenement, @RequestBody DemandeDeComplement demande) {
        return tenir.completer(contexte.depuis(requete), code, evenement, demande);
    }

    @PostMapping(EVENEMENT + "/rapport")
    public VueEvenementDeSecurite rapporter(HttpServletRequest requete, @PathVariable String code,
                                            @PathVariable UUID evenement, @RequestBody DemandeDeRapport demande) {
        return tenir.rapporter(contexte.depuis(requete), code, evenement, demande);
    }

    @GetMapping("/api/exploitation/detections-de-securite")
    public List<VueDetection> aQualifier(HttpServletRequest requete) {
        return qualifier.aQualifier(contexte.depuis(requete));
    }

    @PostMapping("/api/exploitation/detections-de-securite/passage")
    public DetecterLesEvenementsDeSecurite.Passage lancer(HttpServletRequest requete) {
        return detecter.lancer(contexte.depuis(requete));
    }

    @PostMapping("/api/exploitation/etablissements/{code}/detections-de-securite/{detection}/qualification")
    public VueDetection qualifierUneDetection(HttpServletRequest requete, @PathVariable String code,
                                              @PathVariable UUID detection,
                                              @RequestBody DemandeDeQualification demande) {
        return qualifier.qualifier(contexte.depuis(requete), code, detection, demande);
    }

    @GetMapping("/api/evenements-de-securite")
    public List<VueEvenementDeSecurite> pourLEtablissement(HttpServletRequest requete) {
        return consulter.pourLEtablissement(contexte.depuis(requete));
    }

    @PostMapping("/api/evenements-de-securite/{evenement}/observations")
    public VueEvenementDeSecurite observer(HttpServletRequest requete, @PathVariable UUID evenement,
                                           @RequestBody DemandeDObservation demande) {
        return consulter.observer(contexte.depuis(requete), evenement, demande);
    }
}
