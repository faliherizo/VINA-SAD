package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.identite.ConfigurerLaFederation;
import ca.vinaitsolution.telesoin.application.identite.GererLesAccesLocaux;
import ca.vinaitsolution.telesoin.domain.identite.MotifDAccesLocal;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Identités d'un établissement, côté exploitation : son fournisseur d'identités et l'inventaire de
 * ses accès locaux (devis 18.1, 18.3, 18.10, 18.12; ADR-0025).
 *
 * <p>Sous {@code /api/exploitation} : réservé au super-administrateur par la chaîne de sécurité, et
 * chaque modification exige une preuve d'identité récente ({@code ActionsSensibles}).
 */
@RestController
@RequestMapping("/api/exploitation/etablissements/{code}")
public class IdentitesDesEtablissementsController {

    private final ConfigurerLaFederation configurer;
    private final GererLesAccesLocaux accesLocaux;
    private final FournisseurContexte fournisseurContexte;

    public IdentitesDesEtablissementsController(ConfigurerLaFederation configurer, GererLesAccesLocaux accesLocaux,
                                                FournisseurContexte fournisseurContexte) {
        this.configurer = configurer;
        this.accesLocaux = accesLocaux;
        this.fournisseurContexte = fournisseurContexte;
    }

    /**
     * Le secret n'y figure jamais : seulement sa référence ({@code env:NOM_DE_VARIABLE}) — celle du secret partagé, ou
     * celle de la clef privée et du certificat ({@code methodeDuClient} = {@code CERTIFICAT}, ADR-0249).
     */
    public record DemandeFederation(@NotBlank String libelle, @NotBlank String emetteur,
                                    @NotBlank String identifiantClient, @NotBlank String referenceDuSecret,
                                    @NotBlank String revendicationDIdentifiant, List<String> portees,
                                    String approbationDesAttributs, boolean mfaExigeeDuFournisseur,
                                    boolean active, String methodeDuClient, String locataire,
                                    boolean lireLesGroupes) {
    }

    @GetMapping("/federation")
    public ConfigurerLaFederation.VueFederation federation(HttpServletRequest requete, @PathVariable String code) {
        return configurer.consulter(fournisseurContexte.depuis(requete), code);
    }

    @PutMapping("/federation")
    public ConfigurerLaFederation.VueFederation configurerLaFederation(HttpServletRequest requete,
                                                                       @PathVariable String code,
                                                                       @Valid @RequestBody DemandeFederation demande) {
        return configurer.enregistrer(fournisseurContexte.depuis(requete), code, new ConfigurerLaFederation.Reglage(
                demande.libelle(), demande.emetteur(), demande.identifiantClient(), demande.referenceDuSecret(),
                demande.revendicationDIdentifiant(), demande.portees(), demande.approbationDesAttributs(),
                demande.mfaExigeeDuFournisseur(), demande.active(), demande.methodeDuClient(), demande.locataire(),
                demande.lireLesGroupes()));
    }

    /** Essai de connexion du fournisseur enregistré : découverte, clefs, locataire, secret ou certificat (ADR-0249). */
    @GetMapping("/federation/essai")
    public ConfigurerLaFederation.VueEssai essayerLaFederation(HttpServletRequest requete, @PathVariable String code) {
        return configurer.essayer(fournisseurContexte.depuis(requete), code);
    }

    public record DemandeAccesLocal(@NotBlank String compte, @NotNull MotifDAccesLocal motif,
                                    @NotBlank String justification, @NotNull LocalDate revoirAvant) {
    }

    @GetMapping("/acces-locaux")
    public List<GererLesAccesLocaux.VueAccesLocal> accesLocaux(HttpServletRequest requete,
                                                               @PathVariable String code) {
        return accesLocaux.lister(fournisseurContexte.depuis(requete), code);
    }

    @PostMapping("/acces-locaux")
    @ResponseStatus(HttpStatus.CREATED)
    public GererLesAccesLocaux.VueAccesLocal autoriser(HttpServletRequest requete, @PathVariable String code,
                                                       @Valid @RequestBody DemandeAccesLocal demande) {
        return accesLocaux.autoriser(fournisseurContexte.depuis(requete), code, new GererLesAccesLocaux.Autorisation(
                demande.compte(), demande.motif(), demande.justification(), demande.revoirAvant()));
    }

    @DeleteMapping("/acces-locaux/{compte}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirer(HttpServletRequest requete, @PathVariable String code, @PathVariable String compte) {
        accesLocaux.retirer(fournisseurContexte.depuis(requete), code, compte);
    }
}
