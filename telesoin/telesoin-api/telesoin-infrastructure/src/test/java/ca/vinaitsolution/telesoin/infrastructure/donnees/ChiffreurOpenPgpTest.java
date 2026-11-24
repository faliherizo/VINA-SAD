package ca.vinaitsolution.telesoin.infrastructure.donnees;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.donnees.AlgorithmeDeLaCle;
import ca.vinaitsolution.telesoin.domain.donnees.ArchiveChiffree;
import ca.vinaitsolution.telesoin.domain.donnees.ChiffrementDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.CleDuDestinataire;
import ca.vinaitsolution.telesoin.domain.donnees.ClePubliqueIllisible;
import ca.vinaitsolution.telesoin.domain.donnees.CleTropFaible;
import ca.vinaitsolution.telesoin.domain.donnees.EnTeteDuPaquet;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.UUID;
import org.bouncycastle.bcpg.PublicKeyAlgorithmTags;
import org.bouncycastle.bcpg.SymmetricKeyAlgorithmTags;
import org.bouncycastle.openpgp.PGPException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Devis 20.2, 22.1 (ADR-0083) — l'archive chiffrée en OpenPGP pour la clé du destinataire : il la relit en entier,
 * lui seul, et toute altération se voit; la clé reçue à l'écran est lue, éprouvée, ou refusée avec ce qu'il faut
 * corriger.
 */
@DisplayName("Chiffrement OpenPGP de l'archive et lecture de la clé du destinataire (ADR-0083)")
class ChiffreurOpenPgpTest {

    private static final Clock HORLOGE = Clock.fixed(ClesOpenPgpDEssai.MAINTENANT, ZoneOffset.UTC);
    private static final EnTeteDuPaquet ENTETE = new EnTeteDuPaquet(
            UUID.fromString("0f0f0f0f-0000-4000-8000-000000000001"), IdentifiantEtablissement.capitaleNationale(),
            ClesOpenPgpDEssai.MAINTENANT.minusSeconds(60), "admin.donnees");

    private final LecteurDeClePubliqueOpenPgp lecteur = new LecteurDeClePubliqueOpenPgp(HORLOGE);
    private final ChiffreurOpenPgp chiffreur = new ChiffreurOpenPgp(new SecureRandom(), HORLOGE);

    private static String sha256(byte[] octets) throws NoSuchAlgorithmException {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(octets));
    }

    private record Resultat(byte[] chiffre, ChiffrementDuPaquet preuve) {
    }

    private Resultat chiffrer(CleDuDestinataire cle, byte[] archive) throws IOException {
        ByteArrayOutputStream destination = new ByteArrayOutputStream();
        ArchiveChiffree enCours = chiffreur.ouvrir(cle, ENTETE, destination);
        // Écrit par petits morceaux, comme le ZIP le fait, au-delà d'un tampon de 64 Kio.
        for (int debut = 0; debut < archive.length; debut += 1000) {
            enCours.flux().write(archive, debut, Math.min(1000, archive.length - debut));
        }
        enCours.flux().write('!');
        ChiffrementDuPaquet preuve = enCours.terminer();
        return new Resultat(destination.toByteArray(), preuve);
    }

    @Nested
    @DisplayName("chiffrement")
    class Chiffrement {

        @Test
        @DisplayName("le destinataire relit l'archive entière, AES-256 avec paquet d'intégrité; la preuve dit vrai")
        void allerRetour() throws Exception {
            ClesOpenPgpDEssai.Trousseau trousseau = ClesOpenPgpDEssai.rsa3072();
            CleDuDestinataire cle = lecteur.lire(trousseau.armure());
            byte[] archive = "PK".repeat(100_000).getBytes(StandardCharsets.US_ASCII);

            Resultat resultat = chiffrer(cle, archive);
            ClesOpenPgpDEssai.Dechiffre dechiffre = ClesOpenPgpDEssai.dechiffrer(resultat.chiffre(),
                    trousseau.secrete());

            byte[] attendu = (new String(archive, StandardCharsets.US_ASCII) + "!").getBytes(StandardCharsets.US_ASCII);
            assertThat(dechiffre.contenu()).isEqualTo(attendu);
            assertThat(dechiffre.integre()).isTrue();
            assertThat(dechiffre.algorithmeSymetrique()).isEqualTo(SymmetricKeyAlgorithmTags.AES_256);
            assertThat(dechiffre.nom()).isEqualTo("paquet-0f0f0f0f-0000-4000-8000-000000000001.zip");
            assertThat(dechiffre.date()).isEqualTo(ENTETE.produitA());
            assertThat(new String(resultat.chiffre(), StandardCharsets.ISO_8859_1)).doesNotContain("PKPKPKPK");
            assertThat(resultat.preuve().destinataire()).isEqualTo(cle.empreinte());
            assertThat(resultat.preuve().octets()).isEqualTo(resultat.chiffre().length);
            assertThat(resultat.preuve().empreinte().valeur()).isEqualTo(sha256(resultat.chiffre()));
        }

        @Test
        @DisplayName("une clé à courbe elliptique (X25519) chiffre aussi")
        void courbeElliptique() throws Exception {
            ClesOpenPgpDEssai.Trousseau trousseau = ClesOpenPgpDEssai.curve25519();
            CleDuDestinataire cle = lecteur.lire(trousseau.armure());

            Resultat resultat = chiffrer(cle, "archive".getBytes(StandardCharsets.UTF_8));

            assertThat(cle.algorithme()).isEqualTo(AlgorithmeDeLaCle.ECDH);
            assertThat(ClesOpenPgpDEssai.dechiffrer(resultat.chiffre(), trousseau.secrete()).texte())
                    .isEqualTo("archive!");
        }

        @Test
        @DisplayName("un seul octet altéré dans le fichier chiffré se voit au déchiffrement")
        void alterationDetectee() throws Exception {
            ClesOpenPgpDEssai.Trousseau trousseau = ClesOpenPgpDEssai.rsa3072();
            Resultat resultat = chiffrer(lecteur.lire(trousseau.armure()), new byte[10_000]);
            byte[] altere = resultat.chiffre().clone();
            altere[altere.length - 30] ^= 1;

            boolean detecte;
            try {
                detecte = !ClesOpenPgpDEssai.dechiffrer(altere, trousseau.secrete()).integre();
            } catch (RuntimeException rejete) {
                detecte = true;
            }
            assertThat(detecte).isTrue();
        }

        @Test
        @DisplayName("la fermeture du chiffrement ne ferme pas la destination")
        void destinationOuverte() throws Exception {
            ClesOpenPgpDEssai.Trousseau trousseau = ClesOpenPgpDEssai.rsa3072();
            boolean[] fermee = {false};
            OutputStream destination = new ByteArrayOutputStream() {
                @Override
                public void close() {
                    fermee[0] = true;
                }
            };

            chiffreur.ouvrir(lecteur.lire(trousseau.armure()), ENTETE, destination).terminer();

            assertThat(fermee[0]).isFalse();
        }

        @Test
        @DisplayName("une destination en défaut fait échouer le chiffrement, sans le taire")
        void destinationEnDefaut() {
            CleDuDestinataire cle = lecteur.lire(ClesOpenPgpDEssai.rsa3072().armure());
            OutputStream enDefaut = new OutputStream() {
                @Override
                public void write(int octet) throws IOException {
                    throw new IOException("disque plein");
                }
            };

            assertThatThrownBy(() -> chiffreur.ouvrir(cle, ENTETE, enDefaut)).isInstanceOf(UncheckedIOException.class);
        }

        @Test
        @DisplayName("une clé expirée depuis son enregistrement ne chiffre plus")
        void expireeDepuis() {
            CleDuDestinataire cle = new LecteurDeClePubliqueOpenPgp(Clock.fixed(
                    ClesOpenPgpDEssai.MAINTENANT.minusSeconds(86_000), ZoneOffset.UTC))
                    .lire(ClesOpenPgpDEssai.expiree().armure());
            ByteArrayOutputStream destination = new ByteArrayOutputStream();

            assertThatThrownBy(() -> chiffreur.ouvrir(cle, ENTETE, destination))
                    .isInstanceOf(ClePubliqueIllisible.class).hasMessageContaining("expirée");
            assertThat(destination.size()).isZero();
        }
    }

    @Nested
    @DisplayName("lecture de la clé publique")
    class Lecture {

        @Test
        @DisplayName("l'empreinte est celle de la clé principale; algorithme et taille, ceux de la sous-clé qui chiffre")
        void rsa() {
            ClesOpenPgpDEssai.Trousseau trousseau = ClesOpenPgpDEssai.rsa3072();

            CleDuDestinataire cle = lecteur.lire("\n" + trousseau.armure() + "\n");

            assertThat(cle.empreinte().valeur()).isEqualTo(HexFormat.of().withUpperCase()
                    .formatHex(trousseau.publique().getPublicKey().getFingerprint()));
            assertThat(cle.algorithme()).isEqualTo(AlgorithmeDeLaCle.RSA);
            assertThat(cle.bits()).isEqualTo(3072);
            assertThat(cle.armure()).isEqualTo(trousseau.armure().strip());
        }

        @Test
        @DisplayName("une clé ancienne sans drapeaux d'usage chiffre par sa clé principale")
        void sansDrapeaux() {
            assertThat(lecteur.lire(ClesOpenPgpDEssai.sansDrapeaux(3072).armure()).bits()).isEqualTo(3072);
        }

        @Test
        @DisplayName("une courbe 25519 compte pour 256 bits")
        void courbe() {
            assertThat(lecteur.lire(ClesOpenPgpDEssai.curve25519().armure()).bits()).isGreaterThanOrEqualTo(255);
        }

        @Test
        @DisplayName("RSA de 2048 bits : trop faible")
        void tropFaible() {
            String armure = ClesOpenPgpDEssai.rsa(2048).armure();

            assertThatThrownBy(() -> lecteur.lire(armure)).isInstanceOf(CleTropFaible.class)
                    .hasMessageContaining("2048");
        }

        @Test
        @DisplayName("textes refusés, chacun avec ce qu'il faut corriger")
        void textesRefuses() {
            assertThatThrownBy(() -> lecteur.lire(null)).isInstanceOf(ClePubliqueIllisible.class)
                    .hasMessageContaining("Collez");
            assertThatThrownBy(() -> lecteur.lire("  ")).isInstanceOf(ClePubliqueIllisible.class);
            assertThatThrownBy(() -> lecteur.lire("x".repeat(CleOpenPgp.TAILLE_MAXIMALE + 1)))
                    .isInstanceOf(ClePubliqueIllisible.class).hasMessageContaining("64 Ko");
            assertThatThrownBy(() -> lecteur.lire(ClesOpenPgpDEssai.rsa3072().armureSecrete()))
                    .isInstanceOf(ClePubliqueIllisible.class).hasMessageContaining("clé privée");
            assertThatThrownBy(() -> lecteur.lire("ssh-rsa AAAAB3NzaC1yc2E"))
                    .isInstanceOf(ClePubliqueIllisible.class).hasMessageContaining("armure ASCII");
            assertThatThrownBy(() -> lecteur.lire("-----BEGIN PGP PUBLIC KEY BLOCK-----\n\nAAAA====\n"
                    + "-----END PGP PUBLIC KEY BLOCK-----\n")).isInstanceOf(ClePubliqueIllisible.class)
                    .hasMessageContaining("illisible");
            assertThatThrownBy(() -> lecteur.lire(ClesOpenPgpDEssai.deuxCles()))
                    .isInstanceOf(ClePubliqueIllisible.class).hasMessageContaining("une seule");
        }

        @Test
        @DisplayName("clés refusées : révoquée, expirée, sans (sous-)clé de chiffrement en vigueur")
        void clesRefusees() {
            assertThatThrownBy(() -> lecteur.lire(ClesOpenPgpDEssai.revoquee()))
                    .isInstanceOf(ClePubliqueIllisible.class).hasMessageContaining("révoquée");
            assertThatThrownBy(() -> lecteur.lire(ClesOpenPgpDEssai.expiree().armure()))
                    .isInstanceOf(ClePubliqueIllisible.class).hasMessageContaining("expirée");
            assertThatThrownBy(() -> lecteur.lire(ClesOpenPgpDEssai.signatureSeulement().armure()))
                    .isInstanceOf(ClePubliqueIllisible.class).hasMessageContaining("sous-clé de chiffrement");
            assertThatThrownBy(() -> lecteur.lire(ClesOpenPgpDEssai.sousCleExpiree().armure()))
                    .isInstanceOf(ClePubliqueIllisible.class).hasMessageContaining("sous-clé de chiffrement");
        }

        @Test
        @DisplayName("familles d'algorithmes : RSA, ECDH (dont X25519 et X448), et le reste non retenu")
        void familles() {
            assertThat(CleOpenPgp.algorithme(PublicKeyAlgorithmTags.RSA_GENERAL)).isEqualTo(AlgorithmeDeLaCle.RSA);
            assertThat(CleOpenPgp.algorithme(PublicKeyAlgorithmTags.RSA_ENCRYPT)).isEqualTo(AlgorithmeDeLaCle.RSA);
            assertThat(CleOpenPgp.algorithme(PublicKeyAlgorithmTags.ECDH)).isEqualTo(AlgorithmeDeLaCle.ECDH);
            assertThat(CleOpenPgp.algorithme(PublicKeyAlgorithmTags.X25519)).isEqualTo(AlgorithmeDeLaCle.ECDH);
            assertThat(CleOpenPgp.algorithme(PublicKeyAlgorithmTags.X448)).isEqualTo(AlgorithmeDeLaCle.ECDH);
            assertThat(CleOpenPgp.algorithme(PublicKeyAlgorithmTags.ELGAMAL_ENCRYPT))
                    .isEqualTo(AlgorithmeDeLaCle.AUTRE);
        }
    }

    @Nested
    @DisplayName("exceptions de Bouncy Castle")
    class Exceptions {

        @Test
        @DisplayName("rendues non vérifiées, en un seul endroit : la réussite passe, l'échec n'est pas tu")
        void nonVerifiees() {
            assertThat(OperationOpenPgp.sansExceptionVerifiee(() -> "ok")).isEqualTo("ok");
            assertThatThrownBy(() -> OperationOpenPgp.sansExceptionVerifiee(() -> {
                throw new IOException("flux");
            })).isInstanceOf(UncheckedIOException.class);
            assertThatThrownBy(() -> OperationOpenPgp.sansExceptionVerifiee(() -> {
                throw new PGPException("clé");
            })).isInstanceOf(IllegalStateException.class).hasMessageContaining("clé");
        }
    }
}
