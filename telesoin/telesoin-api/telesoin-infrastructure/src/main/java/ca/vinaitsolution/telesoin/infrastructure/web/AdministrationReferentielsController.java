package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.referentiel.AdministrerLesReferentiels;
import ca.vinaitsolution.telesoin.application.referentiel.VueValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.SaisieDeValeur;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * US-202 — l'administration de l'établissement gère ses référentiels (DYN-TA-01).
 *
 * <p>Aucune adresse ne supprime une valeur : c'est la règle, non un oubli (FONC-T04).
 */
@RestController
@RequestMapping("/api/administration/referentiels")
public class AdministrationReferentielsController {

    private final AdministrerLesReferentiels administrer;
    private final FournisseurContexte fournisseurContexte;

    public AdministrationReferentielsController(AdministrerLesReferentiels administrer,
                                                FournisseurContexte fournisseurContexte) {
        this.administrer = administrer;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Saisie d'une valeur; le code n'est lu qu'à la création. */
    public record DemandeDeValeur(String code, String libelleFrancais, String libelleAnglais,
                                  Map<String, String> attributs, UUID parent, String codeExterne) {

        SaisieDeValeur versSaisie() {
            return new SaisieDeValeur(code, new Libelles(libelleFrancais, libelleAnglais), attributs,
                    parent == null ? null : new IdentifiantValeur(parent), codeExterne);
        }
    }

    public record DemandeDeRang(int rang) {
    }

    @GetMapping
    public List<AdministrerLesReferentiels.VueType> types(HttpServletRequest requete) {
        return administrer.types(fournisseurContexte.depuis(requete));
    }

    @GetMapping("/{type}/valeurs")
    public List<VueValeur> valeurs(HttpServletRequest requete, @PathVariable String type) {
        return administrer.valeurs(fournisseurContexte.depuis(requete), type);
    }

    @PostMapping("/{type}/valeurs")
    @ResponseStatus(HttpStatus.CREATED)
    public VueValeur ajouter(HttpServletRequest requete, @PathVariable String type,
                             @RequestBody DemandeDeValeur demande) {
        return administrer.ajouter(fournisseurContexte.depuis(requete), type, demande.versSaisie());
    }

    @PutMapping("/{type}/valeurs/{id}")
    public VueValeur modifier(HttpServletRequest requete, @PathVariable String type, @PathVariable UUID id,
                              @RequestBody DemandeDeValeur demande) {
        return administrer.modifier(fournisseurContexte.depuis(requete), type, id, demande.versSaisie());
    }

    @PostMapping("/{type}/valeurs/{id}/desactivation")
    public VueValeur desactiver(HttpServletRequest requete, @PathVariable String type, @PathVariable UUID id) {
        return administrer.desactiver(fournisseurContexte.depuis(requete), type, id);
    }

    @PostMapping("/{type}/valeurs/{id}/reactivation")
    public VueValeur reactiver(HttpServletRequest requete, @PathVariable String type, @PathVariable UUID id) {
        return administrer.reactiver(fournisseurContexte.depuis(requete), type, id);
    }

    @PostMapping("/{type}/valeurs/{id}/rang")
    public List<VueValeur> deplacer(HttpServletRequest requete, @PathVariable String type, @PathVariable UUID id,
                                    @RequestBody DemandeDeRang demande) {
        return administrer.deplacer(fournisseurContexte.depuis(requete), type, id, demande.rang());
    }
}
