package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.clientexterne.AdministrerLesClientsExternes;
import ca.vinaitsolution.telesoin.application.clientexterne.AdministrerLesClientsExternes.CommandeClient;
import ca.vinaitsolution.telesoin.application.clientexterne.AdministrerLesClientsExternes.VueClient;
import ca.vinaitsolution.telesoin.application.clientexterne.AdministrerLesClientsExternes.VueClientsExternes;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import ca.vinaitsolution.telesoin.infrastructure.securite.externe.ReglagesDeLApiExterne;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administration des clients de l'API d'échange externe par l'établissement (critères 8.4 et 19.2, ADR-0096) :
 * enregistrer, consulter, révoquer. La permission est vérifiée dans le cas d'utilisation.
 *
 * <p>La consultation montre aussi l'émetteur et l'audience que la plateforme exige : l'administration sait ainsi
 * quel émetteur déclarer chez ses partenaires, et voit qu'aucun n'est configuré quand c'est le cas.
 */
@RestController
@RequestMapping("/api/administration/clients-externes")
public class ClientsExternesController {

    private final AdministrerLesClientsExternes administrer;
    private final FournisseurContexte fournisseurContexte;
    private final ReglagesDeLApiExterne reglages;

    public ClientsExternesController(AdministrerLesClientsExternes administrer, FournisseurContexte fournisseurContexte,
                                     ReglagesDeLApiExterne reglages) {
        this.administrer = administrer;
        this.fournisseurContexte = fournisseurContexte;
        this.reglages = reglages;
    }

    /** L'émetteur exigé des jetons, vide s'il n'y en a aucun. */
    public record VueEmetteur(boolean configure, String emetteur, String audience) {
    }

    /** Les clients de l'établissement, le catalogue des scopes et l'émetteur configuré. */
    public record VueAdministration(VueEmetteur emetteur, VueClientsExternes clientsExternes) {
    }

    public record DemandeClient(@NotBlank @Size(max = 255) String identifiantDeClient,
                                @NotBlank @Size(max = 128) String compte, List<String> scopes,
                                Boolean liaisonAuCertificat) {
    }

    public record DemandeRevocation(@NotBlank @Size(max = 500) String motif) {
    }

    @GetMapping
    public VueAdministration consulter(HttpServletRequest requete) {
        VueClientsExternes clients = administrer.lister(fournisseurContexte.depuis(requete));
        return new VueAdministration(new VueEmetteur(reglages.configuree(), reglages.emetteur(), reglages.audience()),
                clients);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VueClient enregistrer(HttpServletRequest requete, @Valid @RequestBody DemandeClient demande) {
        return administrer.enregistrer(fournisseurContexte.depuis(requete), new CommandeClient(
                demande.identifiantDeClient(), demande.compte(), demande.scopes(), demande.liaisonAuCertificat()));
    }

    @PostMapping("/{client}/revocation")
    public VueClient revoquer(HttpServletRequest requete, @PathVariable String client,
                              @Valid @RequestBody DemandeRevocation demande) {
        return administrer.revoquer(fournisseurContexte.depuis(requete), client, demande.motif());
    }
}
