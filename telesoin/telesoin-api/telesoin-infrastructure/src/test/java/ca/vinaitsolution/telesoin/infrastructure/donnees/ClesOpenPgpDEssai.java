package ca.vinaitsolution.telesoin.infrastructure.donnees;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Date;
import org.bouncycastle.bcpg.ArmoredOutputStream;
import org.bouncycastle.bcpg.HashAlgorithmTags;
import org.bouncycastle.bcpg.PublicKeyAlgorithmTags;
import org.bouncycastle.bcpg.sig.KeyFlags;
import org.bouncycastle.crypto.AsymmetricCipherKeyPair;
import org.bouncycastle.crypto.generators.Ed25519KeyPairGenerator;
import org.bouncycastle.crypto.generators.RSAKeyPairGenerator;
import org.bouncycastle.crypto.generators.X25519KeyPairGenerator;
import org.bouncycastle.crypto.params.Ed25519KeyGenerationParameters;
import org.bouncycastle.crypto.params.RSAKeyGenerationParameters;
import org.bouncycastle.crypto.params.X25519KeyGenerationParameters;
import org.bouncycastle.openpgp.PGPEncryptedDataList;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.PGPKeyPair;
import org.bouncycastle.openpgp.PGPKeyRingGenerator;
import org.bouncycastle.openpgp.PGPLiteralData;
import org.bouncycastle.openpgp.PGPPublicKey;
import org.bouncycastle.openpgp.PGPPublicKeyEncryptedData;
import org.bouncycastle.openpgp.PGPPublicKeyRing;
import org.bouncycastle.openpgp.PGPSecretKeyRing;
import org.bouncycastle.openpgp.PGPSignature;
import org.bouncycastle.openpgp.PGPSignatureGenerator;
import org.bouncycastle.openpgp.PGPSignatureSubpacketGenerator;
import org.bouncycastle.openpgp.PGPUtil;
import org.bouncycastle.openpgp.bc.BcPGPObjectFactory;
import org.bouncycastle.openpgp.operator.PGPDigestCalculator;
import org.bouncycastle.openpgp.operator.bc.BcPGPContentSignerBuilder;
import org.bouncycastle.openpgp.operator.bc.BcPGPDigestCalculatorProvider;
import org.bouncycastle.openpgp.operator.bc.BcPGPKeyPair;
import org.bouncycastle.openpgp.operator.bc.BcPublicKeyDataDecryptorFactory;

/**
 * Trousseaux OpenPGP produits pour les essais (ADR-0083) : la clé publique que l'organisme remettrait, et la clé
 * privée qui permet aux essais de déchiffrer comme il le ferait.
 */
public final class ClesOpenPgpDEssai {

    public static final Instant MAINTENANT = Instant.parse("2026-11-24T17:00:00Z");
    private static final SecureRandom ALEATOIRE = new SecureRandom();
    private static final Date CREATION = Date.from(MAINTENANT.minusSeconds(86_400));
    private static Trousseau rsa3072;

    private ClesOpenPgpDEssai() {
    }

    /** Une clé publique et sa clé privée, non protégée par phrase secrète. */
    public record Trousseau(PGPPublicKeyRing publique, PGPSecretKeyRing secrete) {

        public String armure() {
            return armer(encode(publique::getEncoded));
        }

        public String armureSecrete() {
            return armer(encode(secrete::getEncoded));
        }
    }

    /** RSA 3072 : clé principale de signature, sous-clé de chiffrement; produite une fois. */
    public static synchronized Trousseau rsa3072() {
        if (rsa3072 == null) {
            rsa3072 = rsa(3072);
        }
        return rsa3072;
    }

    public static Trousseau rsa(int bits) {
        return trousseau(paire(PublicKeyAlgorithmTags.RSA_GENERAL, rsa(bits, ALEATOIRE), CREATION),
                drapeaux(KeyFlags.CERTIFY_OTHER | KeyFlags.SIGN_DATA, 0),
                paire(PublicKeyAlgorithmTags.RSA_GENERAL, rsa(bits, ALEATOIRE), CREATION),
                drapeaux(KeyFlags.ENCRYPT_COMMS | KeyFlags.ENCRYPT_STORAGE, 0));
    }

    /** Ed25519 pour signer, X25519 (ECDH, courbe 25519) pour chiffrer : la clé par défaut de GnuPG 2.4. */
    public static Trousseau curve25519() {
        Ed25519KeyPairGenerator signature = new Ed25519KeyPairGenerator();
        signature.init(new Ed25519KeyGenerationParameters(ALEATOIRE));
        X25519KeyPairGenerator chiffrement = new X25519KeyPairGenerator();
        chiffrement.init(new X25519KeyGenerationParameters(ALEATOIRE));
        return trousseau(paire(PublicKeyAlgorithmTags.EDDSA_LEGACY, signature.generateKeyPair(), CREATION),
                drapeaux(KeyFlags.CERTIFY_OTHER | KeyFlags.SIGN_DATA, 0),
                paire(PublicKeyAlgorithmTags.ECDH, chiffrement.generateKeyPair(), CREATION),
                drapeaux(KeyFlags.ENCRYPT_COMMS | KeyFlags.ENCRYPT_STORAGE, 0));
    }

    /** Une clé principale qui chiffre elle-même, sans aucun drapeau d'usage, comme les clés anciennes. */
    static Trousseau sansDrapeaux(int bits) {
        return trousseau(paire(PublicKeyAlgorithmTags.RSA_GENERAL, rsa(bits, ALEATOIRE), CREATION), null, null, null);
    }

    /** Une clé de signature seulement : aucune (sous-)clé ne chiffre. */
    static Trousseau signatureSeulement() {
        return trousseau(paire(PublicKeyAlgorithmTags.RSA_GENERAL, rsa(3072, ALEATOIRE), CREATION),
                drapeaux(KeyFlags.CERTIFY_OTHER | KeyFlags.SIGN_DATA, 0), null, null);
    }

    /** La clé principale expire une heure après sa création, il y a un jour. */
    static Trousseau expiree() {
        return trousseau(paire(PublicKeyAlgorithmTags.RSA_GENERAL, rsa(3072, ALEATOIRE), CREATION),
                drapeaux(KeyFlags.CERTIFY_OTHER | KeyFlags.SIGN_DATA | KeyFlags.ENCRYPT_STORAGE, 3600), null, null);
    }

    /** Seule la sous-clé de chiffrement expire, et la clé principale ne chiffre pas. */
    static Trousseau sousCleExpiree() {
        return trousseau(paire(PublicKeyAlgorithmTags.RSA_GENERAL, rsa(3072, ALEATOIRE), CREATION),
                drapeaux(KeyFlags.CERTIFY_OTHER | KeyFlags.SIGN_DATA, 0),
                paire(PublicKeyAlgorithmTags.RSA_GENERAL, rsa(3072, ALEATOIRE), CREATION),
                drapeaux(KeyFlags.ENCRYPT_COMMS, 3600));
    }

    /** La clé RSA 3072 d'essai, révoquée par son détenteur. */
    static String revoquee() {
        try {
            Trousseau trousseau = rsa3072();
            PGPPublicKey principale = trousseau.publique().getPublicKey();
            PGPSignatureGenerator generateur = new PGPSignatureGenerator(
                    new BcPGPContentSignerBuilder(principale.getAlgorithm(), HashAlgorithmTags.SHA256));
            generateur.init(PGPSignature.KEY_REVOCATION,
                    trousseau.secrete().getSecretKey().extractPrivateKey(null));
            PGPPublicKey revoquee = PGPPublicKey.addCertification(principale,
                    generateur.generateCertification(principale));
            return armer(PGPPublicKeyRing.insertPublicKey(trousseau.publique(), revoquee).getEncoded());
        } catch (PGPException | IOException echec) {
            throw new IllegalStateException(echec);
        }
    }

    /** Deux clés publiques dans une même armure. */
    static String deuxCles() {
        try {
            ByteArrayOutputStream octets = new ByteArrayOutputStream();
            octets.write(rsa3072().publique().getEncoded());
            octets.write(rsa(2048).publique().getEncoded());
            return armer(octets.toByteArray());
        } catch (IOException echec) {
            throw new UncheckedIOException(echec);
        }
    }

    /** Déchiffre un message comme le ferait le destinataire, et vérifie son code d'intégrité. */
    public static Dechiffre dechiffrer(byte[] message, PGPSecretKeyRing secrete) {
        try (InputStream entree = PGPUtil.getDecoderStream(new ByteArrayInputStream(message))) {
            Object premier = new BcPGPObjectFactory(entree).nextObject();
            PGPPublicKeyEncryptedData donnees = (PGPPublicKeyEncryptedData) ((PGPEncryptedDataList) premier).get(0);
            InputStream clair = donnees.getDataStream(new BcPublicKeyDataDecryptorFactory(
                    secrete.getSecretKey(donnees.getKeyID()).extractPrivateKey(null)));
            PGPLiteralData litteral = (PGPLiteralData) new BcPGPObjectFactory(clair).nextObject();
            byte[] contenu = litteral.getInputStream().readAllBytes();
            return new Dechiffre(contenu, litteral.getFileName(), litteral.getModificationTime().toInstant(),
                    donnees.isIntegrityProtected() && donnees.verify(), donnees.getSymmetricAlgorithm(
                    new BcPublicKeyDataDecryptorFactory(secrete.getSecretKey(donnees.getKeyID())
                            .extractPrivateKey(null))));
        } catch (IOException echec) {
            throw new UncheckedIOException(echec);
        } catch (PGPException echec) {
            throw new IllegalStateException(echec);
        }
    }

    public record Dechiffre(byte[] contenu, String nom, Instant date, boolean integre, int algorithmeSymetrique) {

        public String texte() {
            return new String(contenu, StandardCharsets.UTF_8);
        }
    }

    private static AsymmetricCipherKeyPair rsa(int bits, SecureRandom aleatoire) {
        RSAKeyPairGenerator generateur = new RSAKeyPairGenerator();
        generateur.init(new RSAKeyGenerationParameters(BigInteger.valueOf(0x10001), aleatoire, bits, 80));
        return generateur.generateKeyPair();
    }

    private static PGPKeyPair paire(int algorithme, AsymmetricCipherKeyPair paire, Date creation) {
        try {
            return new BcPGPKeyPair(algorithme, paire, creation);
        } catch (PGPException echec) {
            throw new IllegalStateException(echec);
        }
    }

    private static PGPSignatureSubpacketGenerator drapeaux(int drapeaux, long expirationEnSecondes) {
        PGPSignatureSubpacketGenerator sous = new PGPSignatureSubpacketGenerator();
        sous.setKeyFlags(false, drapeaux);
        if (expirationEnSecondes > 0) {
            sous.setKeyExpirationTime(false, expirationEnSecondes);
        }
        return sous;
    }

    private static Trousseau trousseau(PGPKeyPair principale, PGPSignatureSubpacketGenerator sesDrapeaux,
                                       PGPKeyPair sousCle, PGPSignatureSubpacketGenerator ceuxDeLaSousCle) {
        try {
            PGPDigestCalculator sha1 = new BcPGPDigestCalculatorProvider().get(HashAlgorithmTags.SHA1);
            PGPKeyRingGenerator generateur = new PGPKeyRingGenerator(PGPSignature.POSITIVE_CERTIFICATION, principale,
                    "Destinataire de l'organisme <destinataire@organisme.example>", sha1,
                    sesDrapeaux == null ? null : sesDrapeaux.generate(), null,
                    new BcPGPContentSignerBuilder(principale.getPublicKey().getAlgorithm(), HashAlgorithmTags.SHA256),
                    null);
            if (sousCle != null) {
                generateur.addSubKey(sousCle, ceuxDeLaSousCle.generate(), null);
            }
            return new Trousseau(generateur.generatePublicKeyRing(), generateur.generateSecretKeyRing());
        } catch (PGPException echec) {
            throw new IllegalStateException(echec);
        }
    }

    private interface Encodage {
        byte[] octets() throws IOException;
    }

    private static byte[] encode(Encodage encodage) {
        try {
            return encodage.octets();
        } catch (IOException echec) {
            throw new UncheckedIOException(echec);
        }
    }

    static String armer(byte[] octets) {
        ByteArrayOutputStream texte = new ByteArrayOutputStream();
        try (ArmoredOutputStream armure = new ArmoredOutputStream(texte)) {
            armure.write(octets);
        } catch (IOException echec) {
            throw new UncheckedIOException(echec);
        }
        return texte.toString(StandardCharsets.US_ASCII);
    }
}
