package ca.vinaitsolution.telesoin.infrastructure.transport;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

/**
 * L'autorité qui signe les certificats des services internes de la pile — antivirus, serveur média, courtier temps
 * réel (Devis 16.9, ADR-0131) — et la seule à laquelle ces liens font confiance.
 *
 * <p>Pourquoi une autorité dédiée plutôt que le magasin de la JVM : un service interne n'a pas de nom public, et un
 * certificat d'une autorité publique quelconque pour ce nom ne doit pas suffire à se faire passer pour lui. Le
 * fichier PEM est celui de l'autorité interne de l'hébergeur; au bac à sable, celui que produit
 * {@code generer-certificats-d-essai.sh}.
 */
public final class AutoriteDesLiensInternes {

    /** TLS 1.3 d'abord, 1.2 au plus bas : SSL, TLS 1.0 et 1.1 ne sont jamais proposés (Devis 16.9). */
    public static final List<String> PROTOCOLES = List.of("TLSv1.3", "TLSv1.2");

    /** L'algorithme d'identification qui fait vérifier le nom du serveur contre son certificat (RFC 2818). */
    public static final String VERIFICATION_DU_NOM = "HTTPS";

    private final TrustManagerFactory confiance;
    private final SSLContext contexte;

    private AutoriteDesLiensInternes(TrustManagerFactory confiance, SSLContext contexte) {
        this.confiance = confiance;
        this.contexte = contexte;
    }

    /** Lit l'autorité (un ou plusieurs certificats PEM) du fichier; un fichier illisible ou vide empêche le démarrage. */
    public static AutoriteDesLiensInternes depuis(Path fichier) {
        Objects.requireNonNull(fichier, "fichier");
        try (InputStream flux = Files.newInputStream(fichier)) {
            Collection<? extends Certificate> certificats =
                    CertificateFactory.getInstance("X.509").generateCertificates(flux);
            if (certificats.isEmpty()) {
                throw new IllegalStateException("Aucun certificat d'autorité dans " + fichier + ".");
            }
            KeyStore magasin = KeyStore.getInstance(KeyStore.getDefaultType());
            magasin.load(null, null);
            int rang = 0;
            for (Certificate certificat : certificats) {
                magasin.setCertificateEntry("autorite-" + rang++, certificat);
            }
            TrustManagerFactory confiance = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            confiance.init(magasin);
            SSLContext contexte = SSLContext.getInstance("TLS");
            contexte.init(null, confiance.getTrustManagers(), null);
            return new AutoriteDesLiensInternes(confiance, contexte);
        } catch (IOException | GeneralSecurityException illisible) {
            throw new IllegalStateException("Autorité des liens internes illisible : " + fichier + ".", illisible);
        }
    }

    /** Les gestionnaires de confiance qui n'admettent que cette autorité. */
    public TrustManagerFactory confiance() {
        return confiance;
    }

    /** Un contexte TLS client qui ne fait confiance qu'à cette autorité. */
    public SSLContext contexte() {
        return contexte;
    }
}
