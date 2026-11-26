package ca.vinaitsolution.telesoin.infrastructure.journal;

import ca.vinaitsolution.telesoin.domain.journal.AncrageDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncrages;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncragesInjoignable;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.journal.NatureDAncrage;
import ca.vinaitsolution.telesoin.domain.journal.TeteDeChaine;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * Coffre des témoins du journal sur un stockage S3 à verrou d'objet en mode conformité (Devis 16.14, ADR-0115).
 *
 * <p>Le témoin est la <strong>clé</strong> de l'objet : {@code journal/<établissement>/<nature>/<rang>-<empreinte>}.
 * Un objet redéposé sous la même clé ajoute une version sans rien changer à ce qu'elle atteste. La relecture liste
 * les <strong>versions</strong>, non les objets courants : un marqueur de suppression masque un objet à la liste
 * ordinaire, jamais ses versions. Le seau doit porter un verrou par défaut en mode {@code COMPLIANCE} d'au moins
 * {@link Reglages#verrouMinimal()}; sinon rien n'est déposé — un témoin effaçable n'atteste de rien.
 */
public class CoffreDesAncragesS3 implements CoffreDesAncrages {

    private static final Pattern CLE = Pattern.compile("journal/[^/]+/(TETE|EPURATION)/(\\d{1,19})-([0-9a-f]{16,128})");
    private static final Duration DELAI = Duration.ofSeconds(20);

    private final Reglages reglages;
    private final HttpClient client;
    private final SignatureAws4 signature;
    private final Clock horloge;

    /**
     * @param adresse       adresse du stockage, sans le seau (« https://coffre:9000 »)
     * @param verrouMinimal durée minimale du verrou : celle que le Devis fixe à la conservation du journal
     */
    public record Reglages(URI adresse, String seau, String region, String cle, String secret, Duration verrouMinimal) {
    }

    public CoffreDesAncragesS3(Reglages reglages, HttpClient client, Clock horloge) {
        this.reglages = reglages;
        this.client = client;
        this.signature = new SignatureAws4(reglages.cle(), reglages.secret(), reglages.region());
        this.horloge = horloge;
    }

    @Override
    public boolean estConfigure() {
        return true;
    }

    @Override
    public void deposer(AncrageDuJournal ancrage) {
        exigerLeVerrou();
        String cle = prefixe(ancrage.etablissement()) + ancrage.nature() + "/" + ancrage.temoin().rang() + "-"
                + ancrage.temoin().empreinte();
        if (envoyer("HEAD", chemin(cle), new byte[0]).statusCode() == 200) {
            return;
        }
        byte[] contenu = "%s %s rang %d empreinte %s%n".formatted(ancrage.etablissement().code(), ancrage.nature(),
                ancrage.temoin().rang(), ancrage.temoin().empreinte()).getBytes(StandardCharsets.UTF_8);
        exiger(envoyer("PUT", chemin(cle), contenu), "dépôt du témoin");
    }

    @Override
    public List<AncrageDuJournal> deposes(IdentifiantEtablissement etablissement) {
        List<AncrageDuJournal> temoins = new ArrayList<>();
        Optional<String> marque = Optional.of("");
        while (marque.isPresent()) {
            Document page = xml(exiger(envoyer("GET", liste(etablissement, marque.get()), new byte[0]),
                    "relecture des témoins"));
            lireLesVersions(page, etablissement, temoins);
            marque = suite(page);
        }
        return temoins.stream().distinct().toList();
    }

    private void exigerLeVerrou() {
        Document verrou = xml(exiger(envoyer("GET", "/" + reglages.seau() + "?object-lock=", new byte[0]),
                "lecture du verrou du seau"));
        long jours = texte(verrou, "Days").map(Long::parseLong)
                .or(() -> texte(verrou, "Years").map(annees -> Long.parseLong(annees) * 365)).orElse(0L);
        if (!texte(verrou, "Mode").equals(Optional.of("COMPLIANCE")) || jours < reglages.verrouMinimal().toDays()) {
            throw new CoffreDesAncragesInjoignable("Le seau des témoins doit porter un verrou par défaut en mode COMPLIANCE "
                    + "d'au moins " + reglages.verrouMinimal().toDays() + " jours.");
        }
    }

    private static void lireLesVersions(Document page, IdentifiantEtablissement etablissement,
                                        List<AncrageDuJournal> temoins) {
        NodeList versions = page.getElementsByTagName("Version");
        for (int i = 0; i < versions.getLength(); i++) {
            String cle = ((Element) versions.item(i)).getElementsByTagName("Key").item(0).getTextContent();
            Matcher lue = CLE.matcher(cle);
            if (lue.matches()) {
                temoins.add(new AncrageDuJournal(etablissement, NatureDAncrage.valueOf(lue.group(1)),
                        new TeteDeChaine(Long.parseLong(lue.group(2)), new Empreinte(lue.group(3)))));
            }
        }
    }

    private static Optional<String> suite(Document page) {
        if (!texte(page, "IsTruncated").equals(Optional.of("true"))) {
            return Optional.empty();
        }
        return Optional.of("&key-marker=" + encoder(texte(page, "NextKeyMarker").orElse(""))
                + texte(page, "NextVersionIdMarker").map(marque -> "&version-id-marker=" + encoder(marque)).orElse(""));
    }

    /* La signature trie elle-même les paramètres. */
    private String liste(IdentifiantEtablissement etablissement, String marque) {
        return "/" + reglages.seau() + "?prefix=" + encoder(prefixe(etablissement)) + "&versions=" + marque;
    }

    private static String prefixe(IdentifiantEtablissement etablissement) {
        return "journal/" + etablissement.code() + "/";
    }

    private String chemin(String cle) {
        return "/" + reglages.seau() + "/" + cle;
    }

    private HttpResponse<byte[]> envoyer(String methode, String chemin, byte[] corps) {
        URI adresse = reglages.adresse().resolve(chemin);
        HttpRequest.Builder requete = HttpRequest.newBuilder(adresse).timeout(DELAI)
                .method(methode, HttpRequest.BodyPublishers.ofByteArray(corps));
        signature.signer(methode, adresse, corps, horloge.instant()).forEach(requete::header);
        if (corps.length > 0) {
            // Exigé par S3 pour un dépôt dans un seau à verrou d'objet.
            requete.header("Content-MD5", Base64.getEncoder().encodeToString(
                    SignatureAws4.primitive(() -> MessageDigest.getInstance("MD5").digest(corps))));
        }
        try {
            return client.send(requete.build(), HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException echec) {
            throw new CoffreDesAncragesInjoignable("Le coffre des témoins du journal ne répond pas.", echec);
        } catch (InterruptedException interruption) {
            Thread.currentThread().interrupt();
            throw new CoffreDesAncragesInjoignable("Échange interrompu avec le coffre des témoins du journal.", interruption);
        }
    }

    private static byte[] exiger(HttpResponse<byte[]> reponse, String geste) {
        if (reponse.statusCode() != 200) {
            throw new CoffreDesAncragesInjoignable("Le coffre des témoins du journal refuse (%s, statut %d)."
                    .formatted(geste, reponse.statusCode()));
        }
        return reponse.body();
    }

    private static Document xml(byte[] contenu) {
        try {
            DocumentBuilderFactory fabrique = DocumentBuilderFactory.newInstance();
            fabrique.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            return fabrique.newDocumentBuilder().parse(new ByteArrayInputStream(contenu));
        } catch (ParserConfigurationException | SAXException | IOException illisible) {
            throw new CoffreDesAncragesInjoignable("Réponse illisible du coffre des témoins du journal.", illisible);
        }
    }

    private static Optional<String> texte(Document document, String balise) {
        NodeList trouvees = document.getElementsByTagName(balise);
        return trouvees.getLength() == 0 ? Optional.empty() : Optional.of(trouvees.item(0).getTextContent());
    }

    private static String encoder(String valeur) {
        return URLEncoder.encode(valeur, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
