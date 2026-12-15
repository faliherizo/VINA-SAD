package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.analytique.LireLeFluxAnalytique;
import ca.vinaitsolution.telesoin.application.plateforme.vhp.GardeDuModuleVhp;
import ca.vinaitsolution.telesoin.domain.analytique.CatalogueAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.PageDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.RequeteAnalytiqueInvalide;
import ca.vinaitsolution.telesoin.domain.analytique.ResultatAnalytique;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.infrastructure.analytique.AccesParCompteDeLectureJdbc;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Flux OData v4 en lecture des vues analytiques (critère 11.3 du Devis, ADR-0098) : le connecteur standard que
 * Power BI (« Flux OData ») et Excel (« À partir d'un flux OData ») lisent sans pilote.
 *
 * <p>Il n'est appelé par aucun écran : c'est l'outil de BI de l'établissement qui le lit, avec un compte de lecture
 * en authentification de base HTTP (dérogation nommée de {@code verifier-adresses.mjs}). La porte du transport le
 * laisse passer; c'est le cas d'utilisation qui authentifie — par la base elle-même —, freine, vérifie l'activation
 * et journalise.
 *
 * <p>Sous-ensemble servi : document de service, {@code $metadata} (CSDL, descriptions du dictionnaire), ensembles avec
 * {@code $select}, {@code $top}, {@code $skip} et pagination par le serveur ({@code @odata.nextLink}). Les autres
 * options ({@code $filter}, {@code $orderby}, {@code $count}…) sont refusées en 501 : l'outil filtre de son côté.
 */
@RestController
@RequestMapping("/api/analytique/odata")
public class FluxAnalytiqueODataController {

    public static final String RACINE = "/api/analytique/odata";
    private static final String DOMAINE = "Telesoin.Analytique";
    private static final MediaType JSON_ODATA = MediaType.parseMediaType(
            "application/json;odata.metadata=minimal;odata.streaming=true;IEEE754Compatible=false;charset=utf-8");
    private static final Set<String> OPTIONS_SERVIES = Set.of("$select", "$top", "$skip", "$format");

    private final LireLeFluxAnalytique flux;
    private final int page;
    private final boolean tlsExige;
    private final GardeDuModuleVhp gardeVhp;

    /**
     * @param page     lignes par page servie avant le lien vers la suivante (1 000 par défaut)
     * @param tlsExige refuse toute connexion non chiffrée, d'après le protocole d'origine transmis par le relais
     *                 (ADR-0098) : l'authentification de base y ferait circuler le mot de passe en clair
     */
    public FluxAnalytiqueODataController(LireLeFluxAnalytique flux,
                                         @Value("${telesoin.analytique.odata.page:1000}") int page,
                                         @Value("${telesoin.analytique.odata.tls-exige:true}") boolean tlsExige,
                                         GardeDuModuleVhp gardeVhp) {
        this.flux = flux;
        this.page = page;
        this.tlsExige = tlsExige;
        this.gardeVhp = gardeVhp;
    }

    /** Document de service : les ensembles, un par vue analytique. */
    @GetMapping
    public ResponseEntity<String> service(HttpServletRequest requete) {
        CatalogueAnalytique catalogue = flux.catalogue(authentifier(requete));
        return json(DocumentsOData.service(racine(requete), catalogue));
    }

    /** Métadonnées CSDL : types, colonnes et descriptions du dictionnaire de données. */
    @GetMapping("/$metadata")
    public ResponseEntity<String> metadonnees(HttpServletRequest requete) {
        CatalogueAnalytique catalogue = flux.catalogue(authentifier(requete));
        return ResponseEntity.ok().header("OData-Version", "4.0").contentType(MediaType.APPLICATION_XML)
                .body(DocumentsOData.metadonnees(DOMAINE, catalogue));
    }

    /** Une page d'un ensemble. */
    @GetMapping("/{ensemble}")
    public ResponseEntity<String> ensemble(HttpServletRequest requete, @PathVariable String ensemble,
                                           @RequestParam Map<String, String> options) {
        exigerDesOptionsServies(options);
        LireLeFluxAnalytique.CompteAuthentifie compte = authentifier(requete);
        if (flux.catalogue(compte).vue(ensemble).isEmpty()) {
            return erreur(HttpStatus.NOT_FOUND, "EnsembleInconnu", "Aucun ensemble « %s ».".formatted(ensemble));
        }
        long saut = entier(options.get("$skip"), 0, "$skip");
        long haut = entier(options.get("$top"), Long.MAX_VALUE, "$top");
        int taille = (int) Math.min(page, haut);
        List<String> selection = options.get("$select") == null ? List.of()
                : Arrays.stream(options.get("$select").split(",")).map(String::strip).filter(nom -> !nom.isEmpty())
                        .filter(nom -> !"rang".equals(nom)).toList();
        if (taille == 0) {
            return json(DocumentsOData.page(racine(requete), ensemble, selection, saut, List.of(), List.of(), null));
        }
        ResultatAnalytique resultat = flux.lire(compte.contexte(), compte, ensemble, selection,
                new PageDeLecture(saut, taille));
        long lues = resultat.lignes().size();
        String suivante = resultat.suite() && haut > lues
                ? suivante(racine(requete), ensemble, options, saut + lues, haut == Long.MAX_VALUE ? null : haut - lues)
                : null;
        return json(DocumentsOData.page(racine(requete), ensemble, selection, saut, resultat.entetes(),
                resultat.lignes(), suivante));
    }

    @ExceptionHandler(LireLeFluxAnalytique.LectureRefusee.class)
    public ResponseEntity<String> refusee(LireLeFluxAnalytique.LectureRefusee refus) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"VINA TELESOIN - lecture analytique\", charset=\"UTF-8\"")
                .header("OData-Version", "4.0").contentType(JSON_ODATA)
                .body(DocumentsOData.erreur("Authentification", refus.getMessage()));
    }

    @ExceptionHandler(LireLeFluxAnalytique.FluxFreine.class)
    public ResponseEntity<String> freine(LireLeFluxAnalytique.FluxFreine freine) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(Math.max(1, freine.attente().toSeconds())))
                .header("OData-Version", "4.0").contentType(JSON_ODATA)
                .body(DocumentsOData.erreur("TropDeTentatives", freine.getMessage()));
    }

    @ExceptionHandler(AccesRefuse.class)
    public ResponseEntity<String> refuse(AccesRefuse refus) {
        return erreur(HttpStatus.FORBIDDEN, "AccesRefuse", refus.getMessage());
    }

    @ExceptionHandler(RequeteAnalytiqueInvalide.class)
    public ResponseEntity<String> invalide(RequeteAnalytiqueInvalide invalide) {
        return erreur(HttpStatus.BAD_REQUEST, "RequeteInvalide", invalide.getMessage());
    }

    /** Sans en-tête {@code WWW-Authenticate} : l'outil n'est pas invité à envoyer son mot de passe en clair. */
    @ExceptionHandler(ConnexionNonChiffree.class)
    public ResponseEntity<String> nonChiffree(ConnexionNonChiffree connexion) {
        return erreur(HttpStatus.FORBIDDEN, "ConnexionNonChiffree", connexion.getMessage());
    }

    @ExceptionHandler(OptionNonServie.class)
    public ResponseEntity<String> nonServie(OptionNonServie option) {
        return erreur(HttpStatus.NOT_IMPLEMENTED, "OptionNonServie", option.getMessage());
    }

    @ExceptionHandler(AccesParCompteDeLectureJdbc.LectureAnalytiqueIndisponible.class)
    public ResponseEntity<String> indisponible(AccesParCompteDeLectureJdbc.LectureAnalytiqueIndisponible panne) {
        return erreur(HttpStatus.SERVICE_UNAVAILABLE, "Indisponible", "Lecture analytique momentanément indisponible.");
    }

    /** Une option de requête que le flux ne sert pas. */
    static class OptionNonServie extends RuntimeException {
        OptionNonServie(String option) {
            super("Option « %s » non servie : seules $select, $top et $skip le sont; filtrez dans l'outil."
                    .formatted(option));
        }
    }

    /** La lecture a été demandée hors TLS. */
    static class ConnexionNonChiffree extends RuntimeException {
        ConnexionNonChiffree() {
            super("Ce flux se lit seulement par une connexion chiffrée : utilisez l'adresse en https.");
        }
    }

    private LireLeFluxAnalytique.CompteAuthentifie authentifier(HttpServletRequest requete) {
        if (tlsExige && !requete.isSecure()) {
            throw new ConnexionNonChiffree();
        }
        String entete = requete.getHeader(HttpHeaders.AUTHORIZATION);
        if (entete == null || !entete.regionMatches(true, 0, "Basic ", 0, 6)) {
            throw new LireLeFluxAnalytique.LectureRefusee();
        }
        String decode;
        try {
            decode = new String(Base64.getDecoder().decode(entete.substring(6).strip()), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException malEncode) {
            throw new LireLeFluxAnalytique.LectureRefusee();
        }
        int separateur = decode.indexOf(':');
        if (separateur < 0) {
            throw new LireLeFluxAnalytique.LectureRefusee();
        }
        LireLeFluxAnalytique.CompteAuthentifie compte =
                flux.authentifier(decode.substring(0, separateur), decode.substring(separateur + 1));
        // Ce flux s'authentifie hors de la chaîne de sécurité : le filtre du module VHP ne le voit pas (ADR-0270).
        gardeVhp.exigerOuvert(compte.contexte().etablissement(), compte.contexte().roles());
        return compte;
    }

    private static void exigerDesOptionsServies(Map<String, String> options) {
        options.keySet().stream().filter(option -> option.startsWith("$") && !OPTIONS_SERVIES.contains(option))
                .findFirst().ifPresent(option -> {
                    throw new OptionNonServie(option);
                });
        String format = options.get("$format");
        if (format != null && !format.toLowerCase(java.util.Locale.ROOT).startsWith("json")
                && !format.toLowerCase(java.util.Locale.ROOT).startsWith("application/json")) {
            throw new OptionNonServie("$format=" + format);
        }
    }

    private static long entier(String valeur, long parDefaut, String option) {
        if (valeur == null) {
            return parDefaut;
        }
        try {
            long lu = Long.parseLong(valeur.strip());
            if (lu < 0) {
                throw new NumberFormatException();
            }
            return lu;
        } catch (NumberFormatException pasUnEntier) {
            throw new RequeteAnalytiqueInvalide("refus.infrastructure.web.attend-entier-positif-non",
                    "{{option}} attend un entier positif, non « {{valeur}} ».",
                    ParametreDeRefus.texte("option", String.valueOf(option)),
                    ParametreDeRefus.texte("valeur", String.valueOf(valeur)));
        }
    }

    private static String racine(HttpServletRequest requete) {
        return ServletUriComponentsBuilder.fromContextPath(requete).path(RACINE).build().toUriString();
    }

    private static String suivante(String racine, String ensemble, Map<String, String> options, long saut,
                                   Long reste) {
        StringBuilder adresse = new StringBuilder(racine).append('/').append(ensemble).append("?$skip=").append(saut);
        if (options.get("$select") != null) {
            adresse.append("&$select=").append(java.net.URLEncoder.encode(options.get("$select"), StandardCharsets.UTF_8));
        }
        if (reste != null) {
            adresse.append("&$top=").append(reste);
        }
        return adresse.toString();
    }

    private static ResponseEntity<String> json(String corps) {
        return ResponseEntity.ok().header("OData-Version", "4.0").contentType(JSON_ODATA).body(corps);
    }

    private static ResponseEntity<String> erreur(HttpStatus statut, String code, String message) {
        return ResponseEntity.status(statut).header("OData-Version", "4.0").contentType(JSON_ODATA)
                .body(DocumentsOData.erreur(code, message));
    }
}
