package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.usager.ConsulterLaChargeDesTerritoires;
import ca.vinaitsolution.telesoin.application.usager.RattacherLesUsagers;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Territoire de résidence et programmes des usagers, et charge des territoires qui en découle
 * (critères 1.3, 5.10 et 12.1 du Devis). Les droits se décident par permission dans les cas
 * d'utilisation.
 */
@RestController
@RequestMapping("/api/registre-usagers")
public class RattachementsDesUsagersController {

    private final RattacherLesUsagers rattacher;
    private final ConsulterLaChargeDesTerritoires charge;
    private final FournisseurContexte fournisseurContexte;

    public RattachementsDesUsagersController(RattacherLesUsagers rattacher, ConsulterLaChargeDesTerritoires charge,
                                             FournisseurContexte fournisseurContexte) {
        this.rattacher = rattacher;
        this.charge = charge;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Territoire vide : aucun; programmes : identifiants de valeurs du référentiel « programme ». */
    public record DemandeRattachement(String territoire, Set<UUID> programmes) {
    }

    @GetMapping("/rattachements")
    public Page<RattacherLesUsagers.VueRattachement> rechercher(HttpServletRequest requete,
                                                                @RequestParam(required = false) String terme,
                                                                @RequestParam(defaultValue = "0") int page,
                                                                @RequestParam(defaultValue = "25") int taille) {
        return rattacher.rechercher(contexte(requete), terme, new Pagination(page, taille));
    }

    @PutMapping("/{identifiant}/rattachement")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rattacher(HttpServletRequest requete, @PathVariable UUID identifiant,
                          @RequestBody DemandeRattachement demande) {
        rattacher.rattacher(contexte(requete), new IdentifiantUsager(identifiant),
                new RattacherLesUsagers.CommandeRattachement(demande.territoire(), demande.programmes()));
    }

    @GetMapping("/charge-des-territoires")
    public ConsulterLaChargeDesTerritoires.VueCharge chargeDesTerritoires(HttpServletRequest requete) {
        return charge.consulter(contexte(requete));
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
