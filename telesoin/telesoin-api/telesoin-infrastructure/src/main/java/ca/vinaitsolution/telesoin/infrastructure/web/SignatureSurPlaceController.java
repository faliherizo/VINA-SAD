package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.servicerendu.CommandeConstat;
import ca.vinaitsolution.telesoin.application.servicerendu.SignatureSurPlaceDeLUsager;
import ca.vinaitsolution.telesoin.application.servicerendu.SignatureSurPlaceDeLUsager.PresenceDeLIntervenant;
import ca.vinaitsolution.telesoin.application.servicerendu.SignatureSurPlaceDeLUsager.VueSessionSurPlace;
import ca.vinaitsolution.telesoin.domain.signature.PreuveDAuthentification;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import ca.vinaitsolution.telesoin.infrastructure.securite.EtablirLaSessionHttp;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * La signature de l'usager, ou de son représentant légal, sur place, dans une session intégrée du fournisseur de
 * signature (critère 7.6, ADR-0209). Le corps est la confirmation qu'on fait signer, telle qu'elle sera envoyée : son
 * récapitulatif fait l'empreinte de l'enveloppe. La confirmation elle-même reste {@code POST …/occurrences/{id}}, avec
 * l'enveloppe dans la preuve.
 *
 * <p>L'intervenant présent est attesté au fournisseur avec la preuve d'identité de sa session (instant et méthodes);
 * l'ouverture ne la consomme pas : ce n'est pas lui qui signe. Une identité de développement (en-têtes) n'a pas de
 * preuve de session : elle n'atteste aucune méthode.
 */
@RestController
@RequestMapping("/api/services-rendus/occurrences/{occurrence}/signature-sur-place")
public class SignatureSurPlaceController {

    private final SignatureSurPlaceDeLUsager surPlace;
    private final FournisseurContexte fournisseurContexte;
    private final Clock horloge;

    public SignatureSurPlaceController(SignatureSurPlaceDeLUsager surPlace, FournisseurContexte fournisseurContexte,
                                       Clock horloge) {
        this.surPlace = surPlace;
        this.fournisseurContexte = fournisseurContexte;
        this.horloge = horloge;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VueSessionSurPlace ouvrir(HttpServletRequest requete, @PathVariable String occurrence,
                                     @RequestBody CommandeConstat commande) {
        PreuveDAuthentification preuve = EtablirLaSessionHttp.preuve(requete.getSession(false))
                .orElseGet(() -> new PreuveDAuthentification(horloge.instant(), Set.of()));
        return surPlace.ouvrir(fournisseurContexte.depuis(requete), occurrence, commande, new PresenceDeLIntervenant(
                preuve.authentifieeA(), preuve.methodes(), requete.getLocale().getLanguage()));
    }

    @PostMapping("/{enveloppe}/annulation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void annuler(HttpServletRequest requete, @PathVariable String occurrence, @PathVariable String enveloppe,
                        @RequestBody CommandeConstat commande) {
        surPlace.annuler(fournisseurContexte.depuis(requete), occurrence, enveloppe, commande);
    }

    /** Le fournisseur ne répond pas : rien n'est ouvert, l'intervenant réessaie ou fait signer sur l'appareil. */
    @ExceptionHandler(SignatureElectroniqueIndisponible.class)
    public ProblemDetail indisponible(SignatureElectroniqueIndisponible indisponible) {
        ProblemDetail probleme = ProblemDetail.forStatus(HttpStatus.SERVICE_UNAVAILABLE);
        probleme.setTitle("Signature électronique indisponible");
        probleme.setDetail(indisponible.getMessage());
        return probleme;
    }
}
