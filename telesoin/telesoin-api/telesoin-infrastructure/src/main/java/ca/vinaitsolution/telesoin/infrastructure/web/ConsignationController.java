package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.exercice.AdministrerLaConsignation;
import ca.vinaitsolution.telesoin.application.exercice.CatalogueDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Consignation par champ d'exercice (Devis 4.1, 4.7; ADR-0039, ADR-0056) : les règles par type de note, par
 * formulaire, par type de plan et par paramètre mesuré, et les champs d'exercice que l'administration reconnaît
 * à chaque compte.
 *
 * <p>Aucun DELETE : une règle se redéfinit, un champ se retire par un mouvement inscrit au registre.
 */
@RestController
@RequestMapping("/api/consignation")
public class ConsignationController {

    private final AdministrerLaConsignation administrer;
    private final FournisseurContexte fournisseurContexte;

    public ConsignationController(AdministrerLaConsignation administrer, FournisseurContexte fournisseurContexte) {
        this.administrer = administrer;
        this.fournisseurContexte = fournisseurContexte;
    }

    /**
     * @param champs                 champs d'exercice autorisés (valeurs du référentiel « profession »);
     *                               vide : aucun champ exigé
     * @param motifDeCorrectionExige toute correction de ce type exige-t-elle un motif
     */
    public record DemandeRegle(@NotNull @Size(max = 40) Set<UUID> champs, boolean motifDeCorrectionExige) {
    }

    /** Ce qu'une règle peut désigner : types de note et de plan, formulaires, paramètres (ADR-0056). */
    @GetMapping("/references")
    public List<CatalogueDeConsignation.ReferenceConsignable> references(HttpServletRequest requete) {
        return administrer.references(fournisseurContexte.depuis(requete));
    }

    @GetMapping("/regles")
    public List<AdministrerLaConsignation.VueRegle> regles(HttpServletRequest requete) {
        return administrer.regles(fournisseurContexte.depuis(requete));
    }

    @PutMapping("/regles/{nature}/{reference}")
    public AdministrerLaConsignation.VueRegle definir(HttpServletRequest requete,
                                                       @PathVariable NatureDeConsignation nature,
                                                       @PathVariable String reference,
                                                       @Valid @RequestBody DemandeRegle demande) {
        return administrer.definir(fournisseurContexte.depuis(requete), new AdministrerLaConsignation.Definition(
                nature, reference, demande.champs(), demande.motifDeCorrectionExige()));
    }

    @GetMapping("/comptes/{compte}/champs")
    public AdministrerLaConsignation.VueChampsDuCompte champs(HttpServletRequest requete,
                                                              @PathVariable String compte) {
        return administrer.champsDe(fournisseurContexte.depuis(requete), compte);
    }

    @PostMapping("/comptes/{compte}/champs/{champ}")
    public AdministrerLaConsignation.VueChampsDuCompte attribuer(HttpServletRequest requete,
                                                                 @PathVariable String compte,
                                                                 @PathVariable UUID champ) {
        return administrer.attribuer(fournisseurContexte.depuis(requete), compte, champ);
    }

    @PostMapping("/comptes/{compte}/champs/{champ}/retrait")
    public AdministrerLaConsignation.VueChampsDuCompte retirer(HttpServletRequest requete,
                                                               @PathVariable String compte,
                                                               @PathVariable UUID champ) {
        return administrer.retirer(fournisseurContexte.depuis(requete), compte, champ);
    }
}
