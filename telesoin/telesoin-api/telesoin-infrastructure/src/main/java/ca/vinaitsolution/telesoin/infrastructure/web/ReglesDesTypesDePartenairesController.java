package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.partenaire.AdministrerLesReglesDesTypes;
import ca.vinaitsolution.telesoin.application.partenaire.AdministrerLesReglesDesTypes.CommandePlage;
import ca.vinaitsolution.telesoin.application.partenaire.AdministrerLesReglesDesTypes.CommandeRegles;
import ca.vinaitsolution.telesoin.application.partenaire.AdministrerLesReglesDesTypes.VueReglesDesTypes;
import ca.vinaitsolution.telesoin.application.partenaire.AdministrerLesReglesDesTypes.VueVersion;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administration des règles et accès propres à chaque type de prestataire (critère 8.3, ADR-0141) : lire les types et
 * leurs règles en vigueur, l'historique d'un type, publier une nouvelle version motivée. La permission est vérifiée
 * dans le cas d'utilisation.
 */
@RestController
@RequestMapping("/api/administration/regles-des-types-de-partenaires")
public class ReglesDesTypesDePartenairesController {

    private final AdministrerLesReglesDesTypes administrer;
    private final FournisseurContexte fournisseurContexte;

    public ReglesDesTypesDePartenairesController(AdministrerLesReglesDesTypes administrer,
                                                 FournisseurContexte fournisseurContexte) {
        this.administrer = administrer;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandePlage(@NotNull @Size(min = 1, max = 7) List<String> jours,
                               @NotBlank @Size(max = 5) String debut, @NotBlank @Size(max = 5) String fin) {
    }

    /**
     * Les règles saisies : une durée ou un nombre de comptes absent veut dire « sans limite ». Le second facteur nomme
     * celui que le type exige ({@code APPLICATION_D_AUTHENTIFICATION}); « aucun » n'existe pas (ADR-0234).
     */
    public record DemandeRegles(@Size(max = 20) List<String> fonctions, @Size(max = 20) List<String> renseignements,
                                @Size(max = 200) List<UUID> piecesVisibles, @Size(max = 200) List<UUID> piecesDeposables,
                                @Min(1) @Max(3650) Integer dureeMaximaleDuMandat, @NotBlank @Size(max = 40) String secondFacteur,
                                @Valid @Size(max = 28) List<DemandePlage> plages,
                                @Min(0) @Max(10_000) Integer comptesMaximum,
                                @NotNull Boolean approbationDesServicesDeclares, @NotBlank @Size(max = 500) String motif) {
    }

    @GetMapping
    public VueReglesDesTypes consulter(HttpServletRequest requete) {
        return administrer.consulter(fournisseurContexte.depuis(requete));
    }

    @GetMapping("/{type}/versions")
    public List<VueVersion> versions(HttpServletRequest requete, @PathVariable String type) {
        return administrer.versions(fournisseurContexte.depuis(requete), type);
    }

    @PostMapping("/{type}/versions")
    public VueReglesDesTypes publier(HttpServletRequest requete, @PathVariable String type,
                                     @Valid @RequestBody DemandeRegles demande) {
        return administrer.publier(fournisseurContexte.depuis(requete), type, new CommandeRegles(demande.fonctions(),
                demande.renseignements(), demande.piecesVisibles(), demande.piecesDeposables(),
                demande.dureeMaximaleDuMandat(), demande.secondFacteur(),
                demande.plages() == null ? null : demande.plages().stream()
                        .map(plage -> new CommandePlage(plage.jours(), plage.debut(), plage.fin())).toList(),
                demande.comptesMaximum(), demande.approbationDesServicesDeclares(), demande.motif()));
    }
}
