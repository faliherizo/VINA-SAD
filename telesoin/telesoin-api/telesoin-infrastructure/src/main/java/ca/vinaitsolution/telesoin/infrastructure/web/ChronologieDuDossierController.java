package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique;
import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique.Criteres;
import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique.Resultat;
import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique.VueElement;
import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique.VueModification;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Chronologie unifiée et historique du dossier d'un usager (critères 3.4 et 3.6 du Devis, ADR-0042).
 *
 * <p>Tous les filtres sont facultatifs et se cumulent : rubriques (codes, répétés ou séparés par des
 * virgules), période en jours civils de l'établissement ({@code du} et {@code au} compris), auteur,
 * équipe (chronologie seulement) et texte cherché. Les droits se décident dans le cas d'utilisation, puis
 * dans chaque rubrique.
 */
@RestController
@RequestMapping("/api/registre-usagers/{identifiant}/dossier")
public class ChronologieDuDossierController {

    private final ConsulterLeDossierChronologique dossier;
    private final FournisseurContexte fournisseurContexte;

    public ChronologieDuDossierController(ConsulterLeDossierChronologique dossier,
                                          FournisseurContexte fournisseurContexte) {
        this.dossier = dossier;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping("/chronologie")
    @SuppressWarnings("java:S107") // Paramètres de requête, chacun un filtre facultatif.
    public Resultat<VueElement> chronologie(
            HttpServletRequest requete, @PathVariable UUID identifiant,
            @RequestParam(required = false) List<String> rubriques,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
            @RequestParam(required = false) String auteur, @RequestParam(required = false) UUID equipe,
            @RequestParam(required = false) String texte, @RequestParam(required = false) String service,
            @RequestParam(required = false) String acte,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int taille) {
        return dossier.chronologie(fournisseurContexte.depuis(requete), new IdentifiantUsager(identifiant),
                new Criteres(rubriques(rubriques), du, au, auteur, equipe, texte, service, acte),
                new Pagination(page, taille));
    }

    @GetMapping("/historique")
    @SuppressWarnings("java:S107") // Paramètres de requête, chacun un filtre facultatif.
    public Resultat<VueModification> historique(
            HttpServletRequest requete, @PathVariable UUID identifiant,
            @RequestParam(required = false) List<String> rubriques,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
            @RequestParam(required = false) String auteur, @RequestParam(required = false) String texte,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int taille) {
        return dossier.historique(fournisseurContexte.depuis(requete), new IdentifiantUsager(identifiant),
                new Criteres(rubriques(rubriques), du, au, auteur, null, texte), new Pagination(page, taille));
    }

    private static Set<String> rubriques(List<String> rubriques) {
        return rubriques == null ? Set.of() : Set.copyOf(rubriques);
    }
}
