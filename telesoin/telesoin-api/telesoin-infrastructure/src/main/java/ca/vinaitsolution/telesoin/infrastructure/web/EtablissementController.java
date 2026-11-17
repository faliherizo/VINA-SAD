package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.tenant.GererLesEtablissements;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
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
 * Registre des établissements, réservé à l'exploitant de la plateforme.
 *
 * <p>Sous « /api/exploitation » et non « /api/administration » : la distinction se lit à l'adresse.
 * L'administration est celle d'un établissement, l'exploitation est celle de la plateforme, et
 * confondre les deux dans un même préfixe reviendrait à confier la même porte à deux métiers dont
 * l'un ne doit jamais franchir la cloison que l'autre habite.
 */
@RestController
@RequestMapping("/api/exploitation/etablissements")
public class EtablissementController {

    private final GererLesEtablissements gererLesEtablissements;
    private final FournisseurContexte fournisseurContexte;

    public EtablissementController(GererLesEtablissements gererLesEtablissements,
                                   FournisseurContexte fournisseurContexte) {
        this.gererLesEtablissements = gererLesEtablissements;
        this.fournisseurContexte = fournisseurContexte;
    }

    /**
     * Code d'un établissement.
     *
     * <p>Contraint dès la frontière : il est recopié dans chaque ligne de chaque table, et un code
     * portant une espace ou un accent se retrouverait dans quatre cents dossiers avant qu'on ne s'en
     * aperçoive. Majuscules, chiffres et tirets — rien d'autre.
     */
    public record DemandeInscription(
            @NotBlank(message = "Le code de l'établissement est obligatoire.")
            @Pattern(regexp = "[A-Z0-9-]{3,32}",
                    message = "Le code est en majuscules, chiffres et tirets, de 3 à 32 caractères.")
            String code,

            @NotBlank(message = "Le nom de l'établissement est obligatoire.")
            String nom,

            /* En préparation : fermé aux sessions le temps de la configuration (DYN-SA-02). */
            boolean enPreparation) {
    }

    public record DemandeRenommage(@NotBlank String nom) {
    }

    @GetMapping
    public List<GererLesEtablissements.VueEtablissement> lister(HttpServletRequest requete) {
        return gererLesEtablissements.lister(fournisseurContexte.depuis(requete));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GererLesEtablissements.VueEtablissement inscrire(
            HttpServletRequest requete, @Valid @RequestBody DemandeInscription demande) {
        return gererLesEtablissements.inscrire(fournisseurContexte.depuis(requete),
                new GererLesEtablissements.Inscription(demande.code(), demande.nom(), demande.enPreparation()));
    }

    @PostMapping("/{code}/suspension")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void suspendre(HttpServletRequest requete, @PathVariable String code) {
        gererLesEtablissements.suspendre(fournisseurContexte.depuis(requete), code);
    }

    @PostMapping("/{code}/reactivation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reactiver(HttpServletRequest requete, @PathVariable String code) {
        gererLesEtablissements.reactiver(fournisseurContexte.depuis(requete), code);
    }

    @PostMapping("/{code}/mise-en-service")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void mettreEnService(HttpServletRequest requete, @PathVariable String code) {
        gererLesEtablissements.mettreEnService(fournisseurContexte.depuis(requete), code);
    }

    @PostMapping("/{code}/engagement-de-cloture")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void engagerLaCloture(HttpServletRequest requete, @PathVariable String code) {
        gererLesEtablissements.engagerLaCloture(fournisseurContexte.depuis(requete), code);
    }

    @PostMapping("/{code}/cloture")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cloturer(HttpServletRequest requete, @PathVariable String code) {
        gererLesEtablissements.cloturer(fournisseurContexte.depuis(requete), code);
    }

    @PostMapping("/{code}/nom")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void renommer(HttpServletRequest requete, @PathVariable String code,
                         @Valid @RequestBody DemandeRenommage demande) {
        gererLesEtablissements.renommer(fournisseurContexte.depuis(requete), code, demande.nom());
    }
}
