package ca.vinaitsolution.telesoin.infrastructure.documents;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import ca.vinaitsolution.telesoin.infrastructure.journal.SignatureAws4;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * Entrepôt des contenus de pièces jointes sur un stockage objet S3 compatible — MinIO auto-hébergé (critère 3.7,
 * ADR-0061, ADR-0161) : un seau dédié, un préfixe par établissement puis par usager, un objet par pièce. Les octets
 * sont déjà chiffrés par la clé de l'établissement (ADR-0060) : le stockage ne voit jamais de contenu en clair.
 *
 * <p>Même contrat observable que l'adaptateur Azure Blob : un contenu ne s'écrase pas, un absent est introuvable, les
 * effacements comptent ce qu'ils effacent. Le seau ne doit pas être versionné : un effacement y laisserait une version
 * antérieure, et la destruction de fin de contrat (Devis 22.4) n'en serait pas une. {@link #exigerLeSeau()} le vérifie
 * au démarrage.
 */
public class EntrepotDeDocumentsS3 implements EntrepotDeDocuments {

    private static final Duration DELAI = Duration.ofSeconds(30);
    private static final int REUSSI = 200;
    private static final int INTROUVABLE = 404;
    private static final int DEJA_PRESENT = 412;
    private static final byte[] VIDE = new byte[0];

    private final Reglages reglages;
    private final HttpClient client;
    private final SignatureAws4 signature;
    private final Clock horloge;

    /** @param adresse adresse du stockage, sans le seau (« https://documents:9000 ») */
    public record Reglages(URI adresse, String seau, String region, String cle, String secret) {

        @Override
        public String toString() {
            return "Reglages[" + adresse + ", " + seau + ", " + region + "]";
        }
    }

    public EntrepotDeDocumentsS3(Reglages reglages, HttpClient client, Clock horloge) {
        this.reglages = reglages;
        this.client = client;
        this.signature = new SignatureAws4(reglages.cle(), reglages.secret(), reglages.region());
        this.horloge = horloge;
    }

    /** Le préfixe d'un établissement : minuscules, chiffres et traits d'union simples, comme le conteneur Azure. */
    static String prefixe(IdentifiantEtablissement etablissement) {
        return ("telesoin-" + etablissement.code().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-"))
                .replaceAll("-+$", "") + "/";
    }

    private static String objet(IdentifiantEtablissement etablissement, IdentifiantUsager usager, UUID piece) {
        return prefixe(etablissement) + usager.valeur() + "/" + piece;
    }

    /**
     * Le seau existe, se lit sous ce compte et n'est pas versionné; sinon le démarrage doit échouer plutôt que de
     * ranger des contenus qu'aucune destruction n'effacerait.
     */
    public void exigerLeSeau() {
        HttpResponse<byte[]> reponse = envoyer("GET", "/" + reglages.seau() + "?versioning=", VIDE);
        if (reponse.statusCode() != REUSSI) {
            throw new EntrepotDeDocumentsInjoignable("Le seau des documents « %s » est introuvable ou refusé (statut %d)."
                    .formatted(reglages.seau(), reponse.statusCode()));
        }
        Optional<String> etat = texte(xml(reponse.body()), "Status");
        if (etat.isPresent()) {
            throw new EntrepotDeDocumentsInjoignable(("Le seau des documents « %s » est versionné (%s) : un effacement "
                    + "y laisserait des versions antérieures. Employez un seau sans versions.")
                    .formatted(reglages.seau(), etat.get()));
        }
    }

    @Override
    public void deposer(IdentifiantEtablissement etablissement, IdentifiantUsager usager, UUID piece, byte[] chiffre) {
        HttpResponse<byte[]> reponse = envoyer("PUT", chemin(objet(etablissement, usager, piece)), chiffre);
        if (reponse.statusCode() == DEJA_PRESENT) {
            throw new EntrepotDeDocumentsInjoignable("Un contenu existe déjà pour cette pièce : il ne s'écrase pas.");
        }
        exiger(reponse, "dépôt");
    }

    @Override
    public byte[] lire(IdentifiantEtablissement etablissement, IdentifiantUsager usager, UUID piece) {
        HttpResponse<byte[]> reponse = envoyer("GET", chemin(objet(etablissement, usager, piece)), VIDE);
        if (reponse.statusCode() == INTROUVABLE) {
            throw new RessourceIntrouvable("refus.infrastructure.documents.contenu-introuvable",
                    "Contenu de la pièce jointe introuvable à l'entrepôt.");
        }
        return exiger(reponse, "lecture").body();
    }

    @Override
    public int effacerLUsager(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
        return effacerSous(prefixe(etablissement) + usager.valeur() + "/");
    }

    @Override
    public int effacerLEtablissement(IdentifiantEtablissement etablissement) {
        return effacerSous(prefixe(etablissement));
    }

    @Override
    public int effacerDesPieces(IdentifiantEtablissement etablissement, IdentifiantUsager usager, Set<UUID> pieces) {
        int effaces = 0;
        for (UUID piece : pieces) {
            String cle = objet(etablissement, usager, piece);
            HttpResponse<byte[]> presence = envoyer("HEAD", chemin(cle), VIDE);
            if (presence.statusCode() == INTROUVABLE) {
                continue;
            }
            exiger(presence, "présence d'une pièce");
            effacer(cle);
            effaces++;
        }
        return effaces;
    }

    private int effacerSous(String prefixe) {
        List<String> cles = lister(prefixe);
        cles.forEach(this::effacer);
        return cles.size();
    }

    private void effacer(String cle) {
        exiger(envoyer("DELETE", chemin(cle), VIDE), "effacement");
    }

    /** Toutes les clés sous ce préfixe, page après page. */
    private List<String> lister(String prefixe) {
        List<String> cles = new ArrayList<>();
        Optional<String> suite = Optional.of("");
        while (suite.isPresent()) {
            Document page = xml(exiger(envoyer("GET", "/" + reglages.seau() + "?list-type=2&prefix=" + encoder(prefixe)
                    + suite.get(), VIDE), "liste").body());
            NodeList trouvees = page.getElementsByTagName("Key");
            for (int i = 0; i < trouvees.getLength(); i++) {
                cles.add(trouvees.item(i).getTextContent());
            }
            suite = texte(page, "IsTruncated").filter("true"::equals)
                    .flatMap(tronquee -> texte(page, "NextContinuationToken"))
                    .map(jeton -> "&continuation-token=" + encoder(jeton));
        }
        return cles;
    }

    private String chemin(String cle) {
        return "/" + reglages.seau() + "/" + cle;
    }

    private HttpResponse<byte[]> envoyer(String methode, String chemin, byte[] corps) {
        URI adresse = reglages.adresse().resolve(chemin);
        HttpRequest.Builder requete = HttpRequest.newBuilder(adresse).timeout(DELAI)
                .method(methode, HttpRequest.BodyPublishers.ofByteArray(corps));
        signature.signer(methode, adresse, corps, horloge.instant()).forEach(requete::header);
        if ("PUT".equals(methode)) {
            // Écriture conditionnelle : un contenu déposé ne s'écrase jamais, comme à l'entrepôt Azure.
            requete.header("If-None-Match", "*");
        }
        try {
            return client.send(requete.build(), HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException echec) {
            throw new EntrepotDeDocumentsInjoignable("L'entrepôt des documents ne répond pas.", echec);
        } catch (InterruptedException interruption) {
            Thread.currentThread().interrupt();
            throw new EntrepotDeDocumentsInjoignable("Échange interrompu avec l'entrepôt des documents.", interruption);
        }
    }

    private static HttpResponse<byte[]> exiger(HttpResponse<byte[]> reponse, String geste) {
        int statut = reponse.statusCode();
        if (statut < 200 || statut >= 300) {
            throw new EntrepotDeDocumentsInjoignable("L'entrepôt des documents refuse (%s, statut %d)."
                    .formatted(geste, statut));
        }
        return reponse;
    }

    private static Document xml(byte[] contenu) {
        try {
            DocumentBuilderFactory fabrique = DocumentBuilderFactory.newInstance();
            fabrique.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            return fabrique.newDocumentBuilder().parse(new ByteArrayInputStream(contenu));
        } catch (ParserConfigurationException | SAXException | IOException illisible) {
            throw new EntrepotDeDocumentsInjoignable("Réponse illisible de l'entrepôt des documents.", illisible);
        }
    }

    private static Optional<String> texte(Document document, String balise) {
        NodeList trouvees = document.getElementsByTagName(balise);
        return trouvees.getLength() == 0 ? Optional.empty() : Optional.of(trouvees.item(0).getTextContent());
    }

    /** Encodage RFC 3986 attendu par la signature : espace en %20, astérisque encodé, tilde laissé tel quel. */
    private static String encoder(String valeur) {
        return URLEncoder.encode(valeur, StandardCharsets.UTF_8).replace("+", "%20").replace("*", "%2A")
                .replace("%7E", "~");
    }
}
