package ca.vinaitsolution.telesoin.infrastructure.signature.vinasign;

import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.cert.CertPathBuilder;
import java.security.cert.CertStore;
import java.security.cert.CollectionCertStoreParameters;
import java.security.cert.PKIXBuilderParameters;
import java.security.cert.TrustAnchor;
import java.security.cert.X509CertSelector;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.bouncycastle.asn1.nist.NISTObjectIdentifiers;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cms.CMSException;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.tsp.TSPException;
import org.bouncycastle.tsp.TimeStampToken;

/**
 * Un jeton d'horodatage RFC 3161 relu et vérifié par Télésoin, sans appel réseau (US-653, ADR-0273). Trois questions,
 * toutes nécessaires : porte-t-il sur cette empreinte, est-il signé par le certificat qu'il contient, et ce certificat
 * remonte-t-il à une autorité déclarée? Sans la dernière, n'importe qui fabriquerait un jeton « valide ».
 *
 * <p>La chaîne se juge à l'instant attesté, non au jour de la lecture : un jeton reste vérifiable après l'échéance du
 * certificat qui l'a signé. La révocation n'est pas interrogée : la vérification se fait hors ligne.
 */
final class JetonRfc3161 {

    static final String NIVEAU = "RFC 3161";

    private final TimeStampToken jeton;

    private JetonRfc3161(TimeStampToken jeton) {
        this.jeton = jeton;
    }

    /** Le jeton encodé en base64 (DER); vide s'il est illisible. */
    static Optional<JetonRfc3161> lire(String base64) {
        try {
            return Optional.of(new JetonRfc3161(new TimeStampToken(
                    new CMSSignedData(Base64.getDecoder().decode(base64)))));
        } catch (IllegalArgumentException | CMSException | TSPException | IOException illisible) {
            return Optional.empty();
        }
    }

    Instant instant() {
        return jeton.getTimeStampInfo().getGenTime().toInstant();
    }

    boolean porteSur(EmpreinteDuContenu empreinte) {
        return NISTObjectIdentifiers.id_sha256.equals(jeton.getTimeStampInfo().getMessageImprintAlgOID())
                && empreinte.hex().equals(HexFormat.of().formatHex(jeton.getTimeStampInfo().getMessageImprintDigest()));
    }

    /** Le sujet du certificat de l'autorité, si le jeton est intact et remonte à l'une de ces ancres; vide sinon. */
    Optional<String> autorite(Set<X509Certificate> ancres) {
        try {
            X509Certificate signataire = certificats(porteur -> jeton.getSID().match(porteur)).stream().findFirst().orElseThrow(
                    () -> new GeneralSecurityException("Jeton sans le certificat de son autorité."));
            jeton.validate(new JcaSimpleSignerInfoVerifierBuilder().build(signataire));
            exigerUneChaine(signataire, certificats(porteur -> true), ancres);
            return Optional.of(signataire.getSubjectX500Principal().getName());
        } catch (GeneralSecurityException | TSPException | OperatorCreationException refuse) {
            return Optional.empty();
        }
    }

    /** Les certificats joints au jeton que retient ce choix. */
    private List<X509Certificate> certificats(Predicate<X509CertificateHolder> choix) throws GeneralSecurityException {
        JcaX509CertificateConverter convertisseur = new JcaX509CertificateConverter();
        List<X509Certificate> certificats = new ArrayList<>();
        for (X509CertificateHolder porteur : jeton.getCertificates().getMatches(null)) {
            if (choix.test(porteur)) {
                certificats.add(convertisseur.getCertificate(porteur));
            }
        }
        return certificats;
    }

    private void exigerUneChaine(X509Certificate signataire, List<X509Certificate> certificats,
                                 Set<X509Certificate> ancres) throws GeneralSecurityException {
        X509CertSelector cible = new X509CertSelector();
        cible.setCertificate(signataire);
        PKIXBuilderParameters parametres = new PKIXBuilderParameters(ancres.stream()
                .map(ancre -> new TrustAnchor(ancre, null)).collect(Collectors.toSet()), cible);
        parametres.setRevocationEnabled(false);
        parametres.setDate(Date.from(instant()));
        parametres.addCertStore(CertStore.getInstance("Collection", new CollectionCertStoreParameters(certificats)));
        CertPathBuilder.getInstance("PKIX").build(parametres);
    }
}
