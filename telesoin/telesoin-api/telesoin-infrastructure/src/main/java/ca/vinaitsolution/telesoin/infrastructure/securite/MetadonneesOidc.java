package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee;
import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee.Motif;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.web.client.RestClient;

/**
 * Découverte et clefs publiques des fournisseurs, mises en cache (OpenID Connect Discovery 1.0;
 * RFC 7517; ADR-0025).
 *
 * <p><strong>Rotation des clefs.</strong> Un fournisseur publie la nouvelle clef avant de signer
 * avec, puis retire l'ancienne. Le cache vit une heure; un jeton signé d'une clef inconnue
 * provoque une relecture immédiate — mais au plus une toutes les trente secondes, sans quoi un
 * attaquant qui forge des identifiants de clef au hasard ferait de la plateforme l'outil d'un
 * déni de service contre le fournisseur.
 *
 * <p><strong>Émetteur confirmé.</strong> Le document de découverte doit déclarer l'émetteur
 * configuré, à l'identique : sinon, un document substitué orienterait vers les clefs d'un tiers.
 * Les adresses qu'il désigne obéissent à la même règle que l'émetteur — HTTPS, sauf sur la machine
 * elle-même.
 */
public class MetadonneesOidc {

    static final Duration DUREE_DU_CACHE = Duration.ofHours(1);
    static final Duration RELECTURE_MINIMALE = Duration.ofSeconds(30);

    /** Points publiés par un fournisseur. */
    public record Points(String emetteur, URI autorisation, URI jeton, URI clefs) {
    }

    private record Decouverte(Points points, Instant lueA) {
    }

    private record Clefs(JWKSet jeu, Instant lueA) {
    }

    private final RestClient client;
    private final ObjectMapper lecteur;
    private final Clock horloge;
    private final Map<String, Decouverte> decouvertes = new ConcurrentHashMap<>();
    private final Map<URI, Clefs> clefs = new ConcurrentHashMap<>();

    public MetadonneesOidc(RestClient client, ObjectMapper lecteur, Clock horloge) {
        this.client = client;
        this.lecteur = lecteur;
        this.horloge = horloge;
    }

    public Points points(URI emetteur) {
        String cle = sansBarreFinale(emetteur.toString());
        Instant maintenant = horloge.instant();
        Decouverte connue = decouvertes.get(cle);
        if (connue != null && maintenant.isBefore(connue.lueA().plus(DUREE_DU_CACHE))) {
            return connue.points();
        }
        Points lus = decouvrir(cle);
        decouvertes.put(cle, new Decouverte(lus, maintenant));
        return lus;
    }

    /**
     * La découverte relue chez le fournisseur, cache ignoré puis rafraîchi : l'essai de connexion doit voir ce que le
     * fournisseur publie maintenant, et non ce qu'il publiait il y a une heure (ADR-0249).
     */
    public Points relire(URI emetteur) {
        String cle = sansBarreFinale(emetteur.toString());
        Points lus = decouvrir(cle);
        decouvertes.put(cle, new Decouverte(lus, horloge.instant()));
        return lus;
    }

    /** Le nombre de clefs publiées, relues chez le fournisseur, cache rafraîchi (ADR-0249). */
    public int clefsPubliees(URI adresse) {
        JWKSet relues = lireLesClefs(adresse);
        clefs.put(adresse, new Clefs(relues, horloge.instant()));
        return relues.getKeys().size();
    }

    /** La clef publique de cet identifiant, relue chez le fournisseur si elle est inconnue. */
    public JWK clef(URI adresse, String identifiant) {
        Instant maintenant = horloge.instant();
        Clefs connues = clefs.get(adresse);
        boolean perime = connues == null || !maintenant.isBefore(connues.lueA().plus(DUREE_DU_CACHE));
        Optional<JWK> trouvee = perime ? Optional.empty() : chercher(connues.jeu(), identifiant);
        if (trouvee.isPresent()) {
            return trouvee.get();
        }
        boolean relecturePermise = perime || !maintenant.isBefore(connues.lueA().plus(RELECTURE_MINIMALE));
        if (!relecturePermise) {
            throw new AttestationRefusee(Motif.CLEF_INCONNUE);
        }
        JWKSet relues = lireLesClefs(adresse);
        clefs.put(adresse, new Clefs(relues, maintenant));
        return chercher(relues, identifiant).orElseThrow(() -> new AttestationRefusee(Motif.CLEF_INCONNUE));
    }

    private static Optional<JWK> chercher(JWKSet jeu, String identifiant) {
        if (identifiant == null) {
            // Sans « kid », une seule clef publiée peut convenir; plusieurs seraient une devinette.
            return jeu.getKeys().size() == 1 ? Optional.of(jeu.getKeys().get(0)) : Optional.empty();
        }
        return Optional.ofNullable(jeu.getKeyByKeyId(identifiant));
    }

    private Points decouvrir(String emetteur) {
        JsonNode document = lireJson(URI.create(emetteur + "/.well-known/openid-configuration"));
        String declare = document.path("issuer").asText("");
        if (!sansBarreFinale(declare).equals(emetteur)) {
            throw new AttestationRefusee(Motif.DECOUVERTE_INVALIDE);
        }
        return new Points(declare, adresse(document, "authorization_endpoint"), adresse(document, "token_endpoint"),
                adresse(document, "jwks_uri"));
    }

    private static URI adresse(JsonNode document, String champ) {
        String valeur = document.path(champ).asText("");
        try {
            URI adresse = URI.create(valeur);
            boolean local = "localhost".equals(adresse.getHost()) || "127.0.0.1".equals(adresse.getHost());
            if ("https".equals(adresse.getScheme()) || ("http".equals(adresse.getScheme()) && local)) {
                return adresse;
            }
        } catch (IllegalArgumentException malFormee) {
            // Refusée ci-dessous, comme une adresse absente.
        }
        throw new AttestationRefusee(Motif.DECOUVERTE_INVALIDE);
    }

    private JWKSet lireLesClefs(URI adresse) {
        try {
            return JWKSet.parse(lireTexte(adresse));
        } catch (java.text.ParseException illisible) {
            throw new AttestationRefusee(Motif.DECOUVERTE_INVALIDE);
        }
    }

    private JsonNode lireJson(URI adresse) {
        try {
            return lecteur.readTree(lireTexte(adresse));
        } catch (com.fasterxml.jackson.core.JsonProcessingException illisible) {
            throw new AttestationRefusee(Motif.DECOUVERTE_INVALIDE);
        }
    }

    private String lireTexte(URI adresse) {
        try {
            String texte = client.get().uri(adresse).retrieve().body(String.class);
            if (texte == null) {
                throw new AttestationRefusee(Motif.DECOUVERTE_INVALIDE);
            }
            return texte;
        } catch (org.springframework.web.client.RestClientException injoignable) {
            throw new AttestationRefusee(Motif.FOURNISSEUR_INJOIGNABLE);
        }
    }

    private static String sansBarreFinale(String adresse) {
        return adresse.endsWith("/") ? adresse.substring(0, adresse.length() - 1) : adresse;
    }
}
