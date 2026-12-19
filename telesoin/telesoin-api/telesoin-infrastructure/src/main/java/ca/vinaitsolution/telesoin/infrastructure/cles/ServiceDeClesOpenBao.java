package ca.vinaitsolution.telesoin.infrastructure.cles;

import ca.vinaitsolution.telesoin.domain.cles.CleDetruite;
import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.infrastructure.cles.ClientOpenBao.Reponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Service de clés sur OpenBao, moteur {@code transit} (Devis 16.8, 16.10, 22.4; ADR-0060, ADR-0161) : une clé
 * AES-256-GCM par établissement, non exportable et sans sauvegarde en clair, qui n'enveloppe et ne désenveloppe que des
 * clés de données. La clé ne quitte jamais le coffre; chaque enveloppe nomme la version qui l'a produite.
 *
 * <p>Même contrat observable que l'adaptateur Azure Key Vault : création au premier usage, rotation par ajout de
 * version, cloisonnement entre établissements, et destruction définitive — le moteur {@code transit} n'a pas de
 * corbeille : une clé supprimée n'existe plus, toutes versions comprises. Une version compromise se désactive par la
 * procédure d'exploitation ({@code min_decryption_version}, ADR-0161), hors du port.
 */
public class ServiceDeClesOpenBao implements ServiceDeCles {

    static final String TYPE_DE_CLE = "aes256-gcm96";
    private static final Pattern VERSION_DU_CHIFFRE = Pattern.compile("^[a-z]+:v(\\d+):");
    private static final int INTROUVABLE = 404;

    private final ClientOpenBao client;
    private final String transit;

    /** @param transit chemin de montage du moteur {@code transit} (« transit ») */
    public ServiceDeClesOpenBao(ClientOpenBao client, String transit) {
        this.client = client;
        this.transit = transit;
    }

    /** Le nom de la clé d'un établissement au coffre : le même qu'au coffre Azure (lettres, chiffres, tirets). */
    static String nomDeLaCle(IdentifiantEtablissement etablissement) {
        return "telesoin-" + etablissement.code().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9-]", "-");
    }

    private String prefixeDesVersions(IdentifiantEtablissement etablissement) {
        return "openbao:" + transit + "/" + nomDeLaCle(etablissement) + "/v";
    }

    @Override
    public CleEnveloppee envelopper(IdentifiantEtablissement etablissement, byte[] cleDeDonnees) {
        exigerLaCle(etablissement);
        Reponse chiffre = exiger(client.envoyer("POST", chemin("encrypt", etablissement),
                Map.of("plaintext", Base64.getEncoder().encodeToString(cleDeDonnees))), "enveloppe");
        String enveloppe = chiffre.corps().path("data").path("ciphertext").asString("");
        Matcher version = VERSION_DU_CHIFFRE.matcher(enveloppe);
        if (!version.find()) {
            throw new CoffreDeClesInjoignable("Enveloppe sans version rendue par le coffre de clés.");
        }
        return new CleEnveloppee(prefixeDesVersions(etablissement) + version.group(1),
                enveloppe.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public byte[] desenvelopper(IdentifiantEtablissement etablissement, CleEnveloppee cle) {
        if (!cle.versionDeCle().startsWith(prefixeDesVersions(etablissement))) {
            throw new RegleMetierViolee("refus.infrastructure.cles.cle-enveloppee-d-un-autre-etablissement",
                    "Cette clé enveloppée n'appartient pas à cet établissement.");
        }
        Reponse clair = client.envoyer("POST", chemin("decrypt", etablissement),
                Map.of("ciphertext", new String(cle.octets(), StandardCharsets.UTF_8)));
        if (clair.reussie()) {
            return Base64.getDecoder().decode(clair.corps().path("data").path("plaintext").asString(""));
        }
        if (lireLaCle(etablissement).statut() == INTROUVABLE) {
            throw new CleDetruite("La clé de l'établissement %s a été détruite.".formatted(etablissement.code()));
        }
        throw refus(clair, "désenveloppe");
    }

    @Override
    public String pivoter(IdentifiantEtablissement etablissement) {
        if (!exigerLaCle(etablissement)) {
            exiger(client.envoyer("POST", chemin("keys", etablissement) + "/rotate", Map.of()), "rotation");
        }
        Reponse cle = exiger(lireLaCle(etablissement), "lecture de la clé");
        return prefixeDesVersions(etablissement) + cle.corps().path("data").path("latest_version").asInt();
    }

    /**
     * Permet la suppression de la clé, puis la supprime : le moteur n'en garde rien. Rejouable : une clé déjà
     * détruite n'a plus rien à détruire.
     */
    @Override
    public void detruire(IdentifiantEtablissement etablissement) {
        if (lireLaCle(etablissement).statut() == INTROUVABLE) {
            return;
        }
        exiger(client.envoyer("POST", chemin("keys", etablissement) + "/config", Map.of("deletion_allowed", true)),
                "permission de suppression");
        exiger(client.envoyer("DELETE", chemin("keys", etablissement), null), "suppression");
    }

    /** Crée la clé de l'établissement si elle manque; vrai si elle vient d'être créée. */
    private boolean exigerLaCle(IdentifiantEtablissement etablissement) {
        Reponse existante = lireLaCle(etablissement);
        if (existante.reussie()) {
            return false;
        }
        if (existante.statut() != INTROUVABLE) {
            throw refus(existante, "lecture de la clé");
        }
        exiger(client.envoyer("POST", chemin("keys", etablissement), Map.of("type", TYPE_DE_CLE,
                "exportable", false, "allow_plaintext_backup", false)), "création de la clé");
        return true;
    }

    private Reponse lireLaCle(IdentifiantEtablissement etablissement) {
        return client.envoyer("GET", chemin("keys", etablissement), null);
    }

    private String chemin(String operation, IdentifiantEtablissement etablissement) {
        return "/v1/" + transit + "/" + operation + "/" + nomDeLaCle(etablissement);
    }

    private static Reponse exiger(Reponse reponse, String geste) {
        if (!reponse.reussie()) {
            throw refus(reponse, geste);
        }
        return reponse;
    }

    private static CoffreDeClesInjoignable refus(Reponse reponse, String geste) {
        return new CoffreDeClesInjoignable("Le coffre de clés refuse (%s, statut %d)."
                .formatted(geste, reponse.statut()));
    }
}
