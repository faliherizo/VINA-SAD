package ca.vinaitsolution.telesoin.infrastructure.donnees;

import ca.vinaitsolution.telesoin.domain.donnees.AlgorithmeDeLaCle;
import ca.vinaitsolution.telesoin.domain.donnees.ClePubliqueIllisible;
import ca.vinaitsolution.telesoin.domain.donnees.CleDuDestinataire;
import ca.vinaitsolution.telesoin.domain.donnees.EmpreinteDeCle;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.List;
import org.bouncycastle.bcpg.PublicKeyAlgorithmTags;
import org.bouncycastle.bcpg.sig.KeyFlags;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.PGPPublicKey;
import org.bouncycastle.openpgp.PGPPublicKeyRing;
import org.bouncycastle.openpgp.PGPPublicKeyRingCollection;
import org.bouncycastle.openpgp.PGPSignature;
import org.bouncycastle.openpgp.PGPSignatureSubpacketVector;
import org.bouncycastle.openpgp.PGPUtil;
import org.bouncycastle.openpgp.operator.bc.BcKeyFingerprintCalculator;

/**
 * Une clé publique OpenPGP lue depuis son armure ASCII : sa clé principale, qui la nomme, et la (sous-)clé qui
 * chiffre (RFC 4880 § 11.1, § 5.2.3.21).
 *
 * <p>La sous-clé de chiffrement retenue est la plus récente qui ne soit ni révoquée ni expirée, et dont les
 * drapeaux d'usage, s'ils sont déclarés, permettent le chiffrement; la clé principale ne chiffre qu'à défaut. C'est
 * le choix que fait GnuPG, et celui que l'organisme attend.
 */
record CleOpenPgp(PGPPublicKey principale, PGPPublicKey chiffrement) {

    /** Bien au-delà d'une clé RSA de 8192 bits et de ses signatures; borne la lecture d'un texte reçu. */
    static final int TAILLE_MAXIMALE = 64 * 1024;

    private static final String DEBUT = "-----BEGIN PGP PUBLIC KEY BLOCK-----";
    private static final int DRAPEAUX_DE_CHIFFREMENT = KeyFlags.ENCRYPT_COMMS | KeyFlags.ENCRYPT_STORAGE;

    static CleOpenPgp lire(String armure, Instant maintenant) {
        exigerUneArmurePublique(armure);
        PGPPublicKeyRing anneau = anneauUnique(armure);
        PGPPublicKey principale = anneau.getPublicKey();
        if (principale.hasRevocation()) {
            throw new ClePubliqueIllisible("refus.infrastructure.donnees.cle-revoquee-demandez-destinataire-cle-vigueur",
                    "Cette clé est révoquée : demandez au destinataire sa clé en vigueur.");
        }
        if (expiree(principale, maintenant)) {
            throw new ClePubliqueIllisible("refus.infrastructure.donnees.cle-expiree-demandez-destinataire-prolonger-fournir-nouvelle",
                    "Cette clé est expirée : demandez au destinataire de la prolonger ou d'en fournir une "
                    + "nouvelle.");
        }
        List<PGPPublicKey> candidates = new ArrayList<>();
        anneau.getPublicKeys().forEachRemaining(candidates::add);
        PGPPublicKey chiffrement = candidates.reversed().stream()
                .filter(cle -> cle.isEncryptionKey() && !cle.hasRevocation() && !expiree(cle, maintenant)
                        && permetLeChiffrement(cle))
                .findFirst()
                .orElseThrow(() -> new ClePubliqueIllisible("refus.infrastructure.donnees.cle-porte-sous-cle-chiffrement-vigueur-destinataire",
                        "Cette clé ne porte aucune sous-clé de chiffrement en vigueur : le destinataire doit en "
                        + "ajouter une (gpg --quick-add-key)."));
        return new CleOpenPgp(principale, chiffrement);
    }

    /** Ce que la plateforme en retient; le constructeur refuse une clé trop faible. */
    CleDuDestinataire commeCleDuDestinataire(String armure) {
        return new CleDuDestinataire(
                new EmpreinteDeCle(HexFormat.of().withUpperCase().formatHex(principale.getFingerprint())),
                algorithme(chiffrement.getAlgorithm()), chiffrement.getBitStrength(), armure.strip());
    }

    static AlgorithmeDeLaCle algorithme(int code) {
        return switch (code) {
            case PublicKeyAlgorithmTags.RSA_GENERAL, PublicKeyAlgorithmTags.RSA_ENCRYPT -> AlgorithmeDeLaCle.RSA;
            case PublicKeyAlgorithmTags.ECDH, PublicKeyAlgorithmTags.X25519, PublicKeyAlgorithmTags.X448 ->
                    AlgorithmeDeLaCle.ECDH;
            default -> AlgorithmeDeLaCle.AUTRE;
        };
    }

    private static void exigerUneArmurePublique(String armure) {
        if (armure == null || armure.isBlank()) {
            throw new ClePubliqueIllisible("refus.infrastructure.donnees.collez-cle-publique-destinataire-gpg-armor-export",
                    "Collez la clé publique du destinataire (gpg --armor --export).");
        }
        if (armure.length() > TAILLE_MAXIMALE) {
            throw new ClePubliqueIllisible("refus.infrastructure.donnees.texte-depasse-ko-collez-seule-cle-publique",
                    "Le texte dépasse {{tailleMaximale}} Ko : collez une seule clé publique.",
                    ParametreDeRefus.nombre("tailleMaximale", TAILLE_MAXIMALE / 1024));
        }
        if (armure.contains("PRIVATE KEY BLOCK")) {
            throw new ClePubliqueIllisible("refus.infrastructure.donnees.texte-cle-privee-transmettez-jamais-collez-cle",
                    "Ce texte est une clé privée : ne la transmettez jamais. Collez la clé publique (gpg "
                    + "--armor --export).");
        }
        if (!armure.contains(DEBUT)) {
            throw new ClePubliqueIllisible("refus.infrastructure.donnees.cle-publique-en-armure-attendue",
                    "Le texte doit être une clé publique OpenPGP en armure ASCII, de « {{debut}} » à la ligne de fin.",
                    ParametreDeRefus.texte("debut", DEBUT));
        }
    }

    private static PGPPublicKeyRing anneauUnique(String armure) {
        PGPPublicKeyRingCollection anneaux;
        try (InputStream entree = PGPUtil.getDecoderStream(
                new ByteArrayInputStream(armure.getBytes(StandardCharsets.US_ASCII)))) {
            anneaux = new PGPPublicKeyRingCollection(entree, new BcKeyFingerprintCalculator());
        } catch (IOException | PGPException | RuntimeException illisible) {
            throw new ClePubliqueIllisible("refus.infrastructure.donnees.cle-publique-illisible-verifiez-copiee-entier-lignes",
                    "Clé publique illisible : vérifiez qu'elle est copiée en entier, lignes de début et de fin "
                    + "comprises.");
        }
        Iterator<PGPPublicKeyRing> parcours = anneaux.getKeyRings();
        if (anneaux.size() != 1) {
            throw new ClePubliqueIllisible("refus.infrastructure.donnees.collez-seule-cle-publique-fois",
                    "Collez une seule clé publique à la fois.");
        }
        return parcours.next();
    }

    private static boolean expiree(PGPPublicKey cle, Instant maintenant) {
        long secondes = cle.getValidSeconds();
        return secondes > 0 && cle.getCreationTime().toInstant().plusSeconds(secondes).isBefore(maintenant);
    }

    /*
     * Les drapeaux d'usage sont portés par les signatures de liaison (sous-clé) ou de certification (clé
     * principale). Une clé ancienne qui n'en déclare aucun est acceptée selon son algorithme, comme le fait GnuPG.
     */
    private static boolean permetLeChiffrement(PGPPublicKey cle) {
        boolean declare = false;
        Iterator<PGPSignature> signatures = cle.getSignatures();
        while (signatures.hasNext()) {
            PGPSignatureSubpacketVector sous = signatures.next().getHashedSubPackets();
            if (sous != null && sous.getKeyFlags() != 0) {
                declare = true;
                if ((sous.getKeyFlags() & DRAPEAUX_DE_CHIFFREMENT) != 0) {
                    return true;
                }
            }
        }
        return !declare;
    }
}
