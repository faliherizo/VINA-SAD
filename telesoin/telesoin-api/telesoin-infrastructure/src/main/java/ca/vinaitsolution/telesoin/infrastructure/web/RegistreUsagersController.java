package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.usager.GererLesUsagers;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.usager.RapprochementUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Registre des usagers : rechercher, créer, rapatrier du dossier clinique, importer un fichier.
 *
 * <p>Trois voies d'entrée pour une seule fiche. Elles passent toutes par le même cas d'utilisation,
 * donc par la même validation : une voie d'import qui contournerait les règles produirait des
 * fiches que l'application refuserait ensuite de modifier.
 */
@RestController
@RequestMapping("/api/registre-usagers")
public class RegistreUsagersController {

    /** Un fichier d'usagers pèse quelques dizaines de kilo-octets ; au-delà, ce n'est pas un import. */
    private static final int OCTETS_MAXIMUM = 4 * 1024 * 1024;

    private final GererLesUsagers gererLesUsagers;
    private final FournisseurContexte fournisseurContexte;

    public RegistreUsagersController(GererLesUsagers gererLesUsagers,
                                     FournisseurContexte fournisseurContexte) {
        this.gererLesUsagers = gererLesUsagers;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeCreation(@NotBlank String nam, @NotBlank String nom, @NotBlank String prenom,
                                  @NotNull LocalDate dateDeNaissance, String telephone,
                                  String courriel) {
    }

    public record DemandeRapatriement(@NotBlank String nam, boolean ecraserLesEcarts) {
    }

    @GetMapping
    public Page<GererLesUsagers.VueUsager> rechercher(
            HttpServletRequest requete,
            @RequestParam(required = false) String terme,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int taille,
            @RequestParam(defaultValue = "false") boolean archives) {

        // ADR-0092 : la liste courante écarte les dossiers archivés; le filtre « archivés » les montre seuls.
        return archives
                ? gererLesUsagers.rechercherLesArchives(contexte(requete), terme, new Pagination(page, taille))
                : gererLesUsagers.rechercher(contexte(requete), terme, new Pagination(page, taille));
    }

    @GetMapping("/{identifiant}")
    public GererLesUsagers.VueUsager consulter(HttpServletRequest requete,
                                               @PathVariable UUID identifiant) {
        return gererLesUsagers.consulter(contexte(requete), new IdentifiantUsager(identifiant));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GererLesUsagers.VueUsager creer(HttpServletRequest requete,
                                           @Valid @RequestBody DemandeCreation demande) {
        return gererLesUsagers.creer(contexte(requete), new GererLesUsagers.Saisie(
                demande.nam(), demande.nom(), demande.prenom(), demande.dateDeNaissance(),
                demande.telephone(), demande.courriel()));
    }

    // ------------------------------------------------------- Dossier clinique informatisé

    @GetMapping("/dossier-clinique")
    public GererLesUsagers.VueAnnuaire chercherAuDossierClinique(
            HttpServletRequest requete, @RequestParam(required = false) String terme) {
        return gererLesUsagers.chercherAuDossierClinique(contexte(requete), terme);
    }

    /** Écarts entre le dossier clinique et la fiche locale, avant tout rapatriement. */
    @GetMapping("/dossier-clinique/{nam}/comparaison")
    public RapprochementUsager comparer(HttpServletRequest requete, @PathVariable String nam) {
        return gererLesUsagers.comparer(contexte(requete), nam);
    }

    @PostMapping("/dossier-clinique/rapatriement")
    @ResponseStatus(HttpStatus.CREATED)
    public GererLesUsagers.VueUsager rapatrier(HttpServletRequest requete,
                                               @Valid @RequestBody DemandeRapatriement demande) {
        return gererLesUsagers.rapatrier(contexte(requete), demande.nam(),
                demande.ecraserLesEcarts());
    }

    // ------------------------------------------------------------------- Import de fichier

    public record VueColonnes(List<String> attendues, String exemple) {
    }

    /** Ce que le fichier doit contenir, tel qu'on le documente à l'écran. */
    @GetMapping("/import/format")
    public VueColonnes format(HttpServletRequest requete) {
        return new VueColonnes(gererLesUsagers.colonnesDImport(contexte(requete)),
                "nam;nom;prenom;dateDeNaissance;telephone;courriel");
    }

    /**
     * Importe un fichier d'usagers.
     *
     * <p>Le fichier est lu en UTF-8, puis en Latin-1 s'il ne s'y décode pas : un export de tableur
     * Windows arrive encore couramment dans cet encodage, et le refuser obligerait l'utilisateur à
     * convertir son fichier — ce qu'il fera mal, en perdant les accents.
     */
    @PostMapping("/import")
    public GererLesUsagers.CompteRenduImport importer(HttpServletRequest requete,
                                                      @RequestParam("fichier") MultipartFile fichier) {
        if (fichier == null || fichier.isEmpty()) {
            throw new RegleMetierViolee("refus.infrastructure.web.aucun-fichier-recu", "Aucun fichier reçu.");
        }
        if (fichier.getSize() > OCTETS_MAXIMUM) {
            throw new RegleMetierViolee("refus.infrastructure.web.fichier-depasse-mo",
                    "Le fichier dépasse {{octetsMaximum}} Mo.",
                    ParametreDeRefus.texte("octetsMaximum", String.valueOf(OCTETS_MAXIMUM / (1024 * 1024))));
        }

        byte[] octets;
        try {
            octets = fichier.getBytes();
        } catch (IOException illisible) {
            throw new RegleMetierViolee("refus.infrastructure.web.fichier-pu-etre-lu-reessayez",
                    "Le fichier n'a pas pu être lu. Réessayez.");
        }

        return gererLesUsagers.importerUnFichier(contexte(requete), decoder(octets));
    }

    /**
     * Décode le fichier, en tolérant l'encodage hérité.
     *
     * <p>UTF-8 d'abord ; si le contenu porte le caractère de remplacement, c'est qu'il n'était pas
     * en UTF-8 et l'on relit en Latin-1. Sans cela, « Côté » devient « CÃ´tÃ© » dans la fiche, et
     * l'erreur ne se voit qu'à l'écran de l'intervenante, des jours plus tard. L'import de démarrage
     * (ADR-0128) décode de la même façon.
     */
    static String decoder(byte[] octets) {
        String utf8 = new String(octets, StandardCharsets.UTF_8);
        return utf8.indexOf('�') >= 0 ? new String(octets, StandardCharsets.ISO_8859_1) : utf8;
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
