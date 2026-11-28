package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.tenant.GererLesContacts;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** DYN-SA-01 (US-548, ADR-0148) — contacts de l'organisme pour un établissement, tenus par l'exploitation. */
@RestController
@RequestMapping("/api/exploitation/etablissements/{code}/contacts")
public class ContactsDesEtablissementsController {

    private final GererLesContacts gerer;
    private final FournisseurContexte fournisseurContexte;

    public ContactsDesEtablissementsController(GererLesContacts gerer, FournisseurContexte fournisseurContexte) {
        this.gerer = gerer;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** La liste entière; au plus dix contacts, que le domaine revalide un à un. */
    public record DemandeContacts(
            @NotNull(message = "La liste des contacts est obligatoire, vide s'il n'y en a aucun.")
            @Size(max = 10, message = "Un établissement déclare au plus 10 contacts.")
            List<GererLesContacts.SaisieContact> contacts) {
    }

    @GetMapping
    @Operation(summary = "Contacts de l'organisme pour un établissement",
            description = "Fonction, nom, courriel et téléphone de chaque contact, dans l'ordre de saisie, et le nombre "
                    + "de contacts qu'un établissement peut déclarer. Réservé à l'exploitation (403 sinon); 404 si le "
                    + "code n'est inscrit nulle part.")
    public GererLesContacts.VueContacts consulter(HttpServletRequest requete, @PathVariable String code) {
        return gerer.consulter(fournisseurContexte.depuis(requete), code);
    }

    @PutMapping
    @Operation(summary = "Remplacer les contacts de l'organisme pour un établissement",
            description = "Remplace la liste entière (vide : aucun contact). Chaque contact porte une fonction (80 "
                    + "caractères au plus), un nom, un courriel valide et, s'il est donné, un téléphone; au plus 10, "
                    + "jamais deux fois le même courriel pour la même fonction. 422 sinon, ou si l'établissement est "
                    + "clôturé. La mise à jour est journalisée et versée au journal de l'établissement (DYN-SA-09).")
    public GererLesContacts.VueContacts definir(HttpServletRequest requete, @PathVariable String code,
                                                @Valid @RequestBody DemandeContacts demande) {
        return gerer.definir(fournisseurContexte.depuis(requete), code, demande.contacts());
    }
}
