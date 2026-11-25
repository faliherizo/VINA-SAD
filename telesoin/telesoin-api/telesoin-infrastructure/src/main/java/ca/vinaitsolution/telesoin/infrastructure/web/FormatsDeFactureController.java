package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.facturation.GererLesFormatsDeFacture;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Formats d'import des factures des prestataires : décrire, essayer à blanc, mettre en vigueur (ADR-0110). */
@RestController
@RequestMapping("/api/facturation/formats")
public class FormatsDeFactureController {

    private final GererLesFormatsDeFacture gerer;
    private final FournisseurContexte fournisseurContexte;

    public FormatsDeFactureController(GererLesFormatsDeFacture gerer, FournisseurContexte fournisseurContexte) {
        this.gerer = gerer;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Le motif d'une mise en vigueur. */
    public record DemandeDActivation(@NotBlank @Size(max = 300) String motif) {
    }

    /** Le retour au format hérité, pour un prestataire ou — absent — pour l'établissement, et son motif. */
    public record DemandeDeRetour(UUID prestataire, @NotBlank @Size(max = 300) String motif) {
    }

    @GetMapping
    public GererLesFormatsDeFacture.VueFormats formats(HttpServletRequest requete) {
        return gerer.formats(fournisseurContexte.depuis(requete));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GererLesFormatsDeFacture.VueVersion enregistrer(HttpServletRequest requete,
                                                           @RequestBody GererLesFormatsDeFacture.CommandeFormat commande) {
        return gerer.enregistrer(fournisseurContexte.depuis(requete), commande);
    }

    @PostMapping("/{format}/essais")
    @ResponseStatus(HttpStatus.CREATED)
    public GererLesFormatsDeFacture.VueEssai essayer(HttpServletRequest requete, @PathVariable UUID format,
                                                     @RequestBody GererLesFormatsDeFacture.CommandeEssai commande) {
        return gerer.essayer(fournisseurContexte.depuis(requete), format, commande);
    }

    @PostMapping("/{format}/activation")
    public GererLesFormatsDeFacture.VueFormats activer(HttpServletRequest requete, @PathVariable UUID format,
                                                       @Valid @RequestBody DemandeDActivation demande) {
        return gerer.activer(fournisseurContexte.depuis(requete), format, demande.motif());
    }

    @PostMapping("/retours")
    public GererLesFormatsDeFacture.VueFormats retablir(HttpServletRequest requete,
                                                        @Valid @RequestBody DemandeDeRetour demande) {
        return gerer.retablir(fournisseurContexte.depuis(requete), demande.prestataire(), demande.motif());
    }
}
