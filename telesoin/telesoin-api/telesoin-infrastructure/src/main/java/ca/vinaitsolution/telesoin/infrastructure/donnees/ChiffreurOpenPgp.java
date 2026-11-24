package ca.vinaitsolution.telesoin.infrastructure.donnees;

import static ca.vinaitsolution.telesoin.infrastructure.donnees.OperationOpenPgp.sansExceptionVerifiee;

import ca.vinaitsolution.telesoin.domain.donnees.ArchiveChiffree;
import ca.vinaitsolution.telesoin.domain.donnees.ChiffrementDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.ChiffreurDArchive;
import ca.vinaitsolution.telesoin.domain.donnees.CleDuDestinataire;
import ca.vinaitsolution.telesoin.domain.donnees.EnTeteDuPaquet;
import java.io.OutputStream;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Date;
import org.bouncycastle.bcpg.SymmetricKeyAlgorithmTags;
import org.bouncycastle.openpgp.PGPEncryptedDataGenerator;
import org.bouncycastle.openpgp.PGPLiteralData;
import org.bouncycastle.openpgp.PGPLiteralDataGenerator;
import org.bouncycastle.openpgp.operator.bc.BcPGPDataEncryptorBuilder;
import org.bouncycastle.openpgp.operator.bc.BcPublicKeyKeyEncryptionMethodGenerator;

/**
 * Chiffre l'archive en OpenPGP (RFC 4880) pour la clé publique du destinataire, en flux (ADR-0083) : message
 * binaire, AES-256 avec paquet d'intégrité (SEIPD et MDC, que GnuPG exige), la clé de session chiffrée pour la
 * sous-clé de chiffrement du destinataire. L'archive y est un seul paquet de données littérales, sans recompression
 * — un ZIP est déjà compressé.
 *
 * <p>Déchiffrable par tout outil OpenPGP : {@code gpg --output paquet.zip --decrypt paquet.zip.gpg}.
 *
 * <p>Les paquets sont écrits en longueurs partielles par tampons de 64 Kio : rien ne s'accumule, quelle que soit
 * la taille de l'archive. L'empreinte SHA-256 et la taille du fichier chiffré sont mesurées au passage, sur les
 * octets réellement remis.
 */
public class ChiffreurOpenPgp implements ChiffreurDArchive {

    static final int TAMPON = 1 << 16;

    private final SecureRandom aleatoire;
    private final Clock horloge;

    public ChiffreurOpenPgp(SecureRandom aleatoire, Clock horloge) {
        this.aleatoire = aleatoire;
        this.horloge = horloge;
    }

    @Override
    public ArchiveChiffree ouvrir(CleDuDestinataire cle, EnTeteDuPaquet entete, OutputStream destination) {
        CleOpenPgp lue = CleOpenPgp.lire(cle.armure(), horloge.instant());
        EmpreinteEnFlux mesure = new EmpreinteEnFlux(destination);
        PGPEncryptedDataGenerator enveloppe = new PGPEncryptedDataGenerator(
                new BcPGPDataEncryptorBuilder(SymmetricKeyAlgorithmTags.AES_256)
                        .setWithIntegrityPacket(true)
                        .setSecureRandom(aleatoire));
        enveloppe.addMethod(new BcPublicKeyKeyEncryptionMethodGenerator(lue.chiffrement()).setSecureRandom(aleatoire));
        OutputStream chiffre = sansExceptionVerifiee(() -> enveloppe.open(mesure, new byte[TAMPON]));
        PGPLiteralDataGenerator litteral = new PGPLiteralDataGenerator();
        OutputStream clair = sansExceptionVerifiee(() -> litteral.open(chiffre, PGPLiteralData.BINARY,
                "paquet-" + entete.identifiant() + ".zip", Date.from(entete.produitA()), new byte[TAMPON]));
        return new Enveloppe(clair, litteral, enveloppe, mesure, cle);
    }

    /** Fermer les générateurs écrit les fins de paquets et le code d'intégrité, sans fermer la destination. */
    private record Enveloppe(OutputStream flux, PGPLiteralDataGenerator litteral, PGPEncryptedDataGenerator enveloppe,
                             EmpreinteEnFlux mesure, CleDuDestinataire cle) implements ArchiveChiffree {

        @Override
        public ChiffrementDuPaquet terminer() {
            return sansExceptionVerifiee(() -> {
                litteral.close();
                enveloppe.close();
                mesure.flush();
                return new ChiffrementDuPaquet(cle.empreinte(), mesure.empreinte(), mesure.octets());
            });
        }
    }
}
