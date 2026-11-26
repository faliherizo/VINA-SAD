package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.libelle.GererLesLibellesDeLInterface;
import ca.vinaitsolution.telesoin.application.libelle.GererLesLibellesDeLInterface.VueLibelle;
import ca.vinaitsolution.telesoin.application.libelle.GererLesLibellesDeLInterface.VueSurcharge;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Critère 1.2 (ADR-0087) — les libellés de l'interface : leur administration par l'établissement, et
 * leur lecture par l'interface à son chargement.
 *
 * <p>La validation (clé existante, longueur, aucun HTML, paramètres conservés) est celle du domaine : un
 * refus est un 422 rédigé pour l'administrateur.
 */
@RestController
public class LibellesDeLInterfaceController {

    private static final String FRANCAIS = "fr-CA";

    private final GererLesLibellesDeLInterface gerer;
    private final FournisseurContexte fournisseurContexte;

    public LibellesDeLInterfaceController(GererLesLibellesDeLInterface gerer, FournisseurContexte fournisseurContexte) {
        this.gerer = gerer;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Le texte proposé pour une clé et une langue. */
    public record DemandeDeLibelle(String valeur) {
    }

    @GetMapping("/api/administration/libelles")
    public List<VueLibelle> lister(HttpServletRequest requete, @RequestParam(required = false) String recherche) {
        return gerer.lister(fournisseurContexte.depuis(requete), recherche);
    }

    @GetMapping("/api/administration/libelles/{cle}/historique")
    public List<VueSurcharge> historique(HttpServletRequest requete, @PathVariable String cle) {
        return gerer.historique(fournisseurContexte.depuis(requete), cle);
    }

    @PutMapping("/api/administration/libelles/{cle}/{langue}")
    public VueSurcharge surcharger(HttpServletRequest requete, @PathVariable String cle, @PathVariable String langue,
                                   @RequestBody DemandeDeLibelle demande) {
        return gerer.surcharger(fournisseurContexte.depuis(requete), cle, langue,
                demande == null ? null : demande.valeur());
    }

    @DeleteMapping("/api/administration/libelles/{cle}/{langue}")
    public VueSurcharge retablir(HttpServletRequest requete, @PathVariable String cle, @PathVariable String langue) {
        return gerer.retablir(fournisseurContexte.depuis(requete), cle, langue);
    }

    /**
     * Les libellés effectifs de l'établissement de la personne connectée, dans la langue de la requête.
     *
     * <p>Plusieurs milliers de textes (ADR-0108) : l'empreinte évite de les retransmettre s'ils n'ont pas changé
     * (304). La réponse est privée et toujours revalidée : elle dépend de l'établissement et de la langue. Une
     * empreinte faible survit à la compression du mandataire.
     */
    @GetMapping("/api/interface/libelles")
    public ResponseEntity<Map<String, String>> effectifs(HttpServletRequest requete,
                                                         @RequestHeader(name = "Accept-Language", defaultValue = FRANCAIS)
                                                         String langue) {
        Map<String, String> effectifs = gerer.effectifs(fournisseurContexte.depuis(requete), langue);
        return ResponseEntity.ok().cacheControl(CacheControl.noCache().cachePrivate())
                .varyBy(HttpHeaders.ACCEPT_LANGUAGE, HttpHeaders.COOKIE).eTag(empreinte(effectifs)).body(effectifs);
    }

    /**
     * Les libellés de l'écran de connexion, sans session (ADR-0120) : valeurs livrées des seules clés
     * {@code ecran.connexion.*}, sans surcharge d'établissement. Identiques pour tous : la réponse ne dépend que
     * de la langue.
     */
    @GetMapping("/api/interface/libelles/connexion")
    public ResponseEntity<Map<String, String>> avantConnexion(@RequestHeader(name = "Accept-Language",
            defaultValue = FRANCAIS) String langue) {
        Map<String, String> livres = gerer.avantConnexion(langue);
        return ResponseEntity.ok().cacheControl(CacheControl.noCache())
                .varyBy(HttpHeaders.ACCEPT_LANGUAGE).eTag(empreinte(livres)).body(livres);
    }

    private static String empreinte(Map<String, String> libelles) {
        StringBuilder contenu = new StringBuilder();
        new TreeMap<>(libelles).forEach((cle, valeur) -> contenu.append(cle).append('\u0000').append(valeur).append('\u0000'));
        return "W/\"" + condense("SHA-256", contenu.toString()) + "\"";
    }

    static String condense(String algorithme, String contenu) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance(algorithme).digest(contenu.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException absent) {
            throw new IllegalStateException("SHA-256 est exigé de toute plateforme Java.", absent);
        }
    }
}
