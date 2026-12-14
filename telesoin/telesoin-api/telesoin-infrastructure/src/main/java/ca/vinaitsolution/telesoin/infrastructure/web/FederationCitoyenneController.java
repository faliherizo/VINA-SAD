package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.identite.ConfigurerLaFederationCitoyenne;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * L'identité numérique citoyenne d'un établissement, côté exploitation (US-649, ADR-0264; DYN-05) : désactivée tant que
 * l'exploitation ne l'a pas déclarée et activée.
 *
 * <p>Sous {@code /api/exploitation} : réservé au super-administrateur par la chaîne de sécurité, et chaque modification
 * exige une preuve d'identité récente ({@code ActionsSensibles}).
 */
@RestController
@RequestMapping("/api/exploitation/etablissements/{code}/federation-citoyenne")
public class FederationCitoyenneController {

    private final ConfigurerLaFederationCitoyenne configurer;
    private final FournisseurContexte fournisseurContexte;

    public FederationCitoyenneController(ConfigurerLaFederationCitoyenne configurer,
                                         FournisseurContexte fournisseurContexte) {
        this.configurer = configurer;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Le secret n'y figure jamais : seulement sa référence ({@code env:NOM_DE_VARIABLE}). */
    public record DemandeFederationCitoyenne(@NotBlank @Size(max = 80) String libelle,
                                             @NotBlank @Size(max = 512) String emetteur,
                                             @NotBlank @Size(max = 255) String identifiantClient,
                                             @NotBlank @Size(max = 140) String referenceDuSecret,
                                             @Size(max = 16) List<@NotBlank @Size(max = 64) String> portees,
                                             @Size(max = 512) String approbationDesAttributs,
                                             @Size(max = 8) List<@NotBlank @Size(max = 128) String> niveauxDeGarantie,
                                             @NotBlank @Size(max = 128) String garantieMinimale,
                                             boolean active) {
    }

    @GetMapping
    public ConfigurerLaFederationCitoyenne.VueFederationCitoyenne consulter(HttpServletRequest requete,
                                                                           @PathVariable String code) {
        return configurer.consulter(fournisseurContexte.depuis(requete), code);
    }

    @PutMapping
    public ConfigurerLaFederationCitoyenne.VueFederationCitoyenne enregistrer(
            HttpServletRequest requete, @PathVariable String code,
            @Valid @RequestBody DemandeFederationCitoyenne demande) {
        return configurer.enregistrer(fournisseurContexte.depuis(requete), code,
                new ConfigurerLaFederationCitoyenne.Reglage(demande.libelle(), demande.emetteur(),
                        demande.identifiantClient(), demande.referenceDuSecret(), demande.portees(),
                        demande.approbationDesAttributs(), demande.niveauxDeGarantie(), demande.garantieMinimale(),
                        demande.active()));
    }
}
