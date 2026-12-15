package ca.vinaitsolution.telesoin.infrastructure.signature.vinasign;

import java.io.ByteArrayInputStream;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Les autorités dont Télésoin accepte les jetons d'horodatage (US-653, ADR-0273) : des certificats publics en PEM, un
 * ou plusieurs à la suite, même sur une seule ligne comme un fichier d'environnement les porte. Plusieurs, parce que
 * VinaSign Time a une autorité de relais.
 */
public record AncresDHorodatage(Set<X509Certificate> certificats) {

    private static final Pattern CERTIFICAT = Pattern.compile(
            "-----BEGIN CERTIFICATE-----(.*?)-----END CERTIFICATE-----", Pattern.DOTALL);

    public AncresDHorodatage {
        certificats = Set.copyOf(certificats);
        if (certificats.isEmpty()) {
            throw new IllegalArgumentException("Aucun certificat d'autorité d'horodatage en PEM.");
        }
    }

    public static AncresDHorodatage dePem(String pem) {
        Set<X509Certificate> lus = new LinkedHashSet<>();
        Matcher blocs = CERTIFICAT.matcher(pem);
        try {
            while (blocs.find()) {
                byte[] der = Base64.getDecoder().decode(blocs.group(1).replaceAll("\\\\n|\\s", ""));
                lus.add((X509Certificate) CertificateFactory.getInstance("X.509")
                        .generateCertificate(new ByteArrayInputStream(der)));
            }
        } catch (IllegalArgumentException | CertificateException illisible) {
            throw new IllegalArgumentException("Le certificat de l'autorité d'horodatage est illisible.", illisible);
        }
        return new AncresDHorodatage(lus);
    }
}
