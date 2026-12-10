package ca.vinaitsolution.telesoin.domain.donnees;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Devis 20.2, 22.1 (ADR-0083) — la clé du destinataire, sa force, et la forme de l'archive qu'elle commande. */
@DisplayName("Clé du destinataire et archive chiffrée (ADR-0083)")
class CleDuDestinataireTest {

    private static final EmpreinteDeCle EMPREINTE = new EmpreinteDeCle("0123456789ABCDEF0123456789ABCDEF01234567");
    private static final String ARMURE = "-----BEGIN PGP PUBLIC KEY BLOCK-----\n...";
    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MIDI = Instant.parse("2026-11-24T17:00:00Z");

    private static CleDuDestinataire rsa(int bits) {
        return new CleDuDestinataire(EMPREINTE, AlgorithmeDeLaCle.RSA, bits, ARMURE);
    }

    @Nested
    @DisplayName("force de la clé")
    class Force {

        @ParameterizedTest(name = "{0} de {1} bits : acceptée")
        @CsvSource({"RSA, 3072", "RSA, 4096", "ECDH, 256", "ECDH, 384"})
        void acceptee(AlgorithmeDeLaCle algorithme, int bits) {
            CleDuDestinataire cle = new CleDuDestinataire(EMPREINTE, algorithme, bits, ARMURE);

            assertThat(cle.bits()).isEqualTo(bits);
            assertThat(cle).hasToString("%s %d bits, empreinte %s".formatted(algorithme, bits, EMPREINTE.valeur()));
        }

        @ParameterizedTest(name = "{0} de {1} bits : trop faible")
        @CsvSource({"RSA, 2048", "RSA, 3071", "ECDH, 255"})
        void tropFaible(AlgorithmeDeLaCle algorithme, int bits) {
            assertThatThrownBy(() -> new CleDuDestinataire(EMPREINTE, algorithme, bits, ARMURE))
                    .isInstanceOf(CleTropFaible.class)
                    .hasMessageContaining("Clé trop faible").hasMessageContaining("au moins " + algorithme.minimumDeBits());
        }

        @Test
        @DisplayName("un algorithme non retenu est refusé quelle que soit sa taille")
        void algorithmeNonRetenu() {
            assertThat(AlgorithmeDeLaCle.AUTRE.estRetenu()).isFalse();
            assertThat(AlgorithmeDeLaCle.RSA.estRetenu()).isTrue();
            assertThatThrownBy(() -> new CleDuDestinataire(EMPREINTE, AlgorithmeDeLaCle.AUTRE, 8192, ARMURE))
                    .isInstanceOf(CleTropFaible.class).hasMessageContaining("non retenu")
                    .hasMessageContaining("3072").hasMessageContaining("256");
        }

        @Test
        @DisplayName("empreinte, algorithme et texte sont exigés")
        void champsExiges() {
            assertThatThrownBy(() -> new CleDuDestinataire(null, AlgorithmeDeLaCle.RSA, 4096, ARMURE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CleDuDestinataire(EMPREINTE, null, 4096, ARMURE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CleDuDestinataire(EMPREINTE, AlgorithmeDeLaCle.RSA, 4096, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CleDuDestinataire(EMPREINTE, AlgorithmeDeLaCle.RSA, 4096, " "))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("empreinte OpenPGP")
    class EmpreinteOpenPgp {

        @Test
        @DisplayName("40 signes (version 4) ou 64 (version 6), en majuscules")
        void valides() {
            assertThat(new EmpreinteDeCle("F".repeat(64))).hasToString("F".repeat(64));
            assertThat(EMPREINTE.valeur()).hasSize(40);
        }

        @ParameterizedTest(name = "« {0} » refusée")
        @ValueSource(strings = {"", "ABC", "0123456789abcdef0123456789abcdef01234567",
                "0123456789ABCDEF0123456789ABCDEF0123456", "G123456789ABCDEF0123456789ABCDEF01234567"})
        void invalides(String valeur) {
            assertThatThrownBy(() -> new EmpreinteDeCle(valeur)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("nulle, refusée")
        void nulle() {
            assertThatThrownBy(() -> new EmpreinteDeCle(null)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("clé enregistrée")
    class Enregistree {

        @Test
        @DisplayName("porte son établissement, la clé, son auteur et sa date")
        void complete() {
            CleEnregistree cle = new CleEnregistree(CAPITALE, rsa(4096), "admin", MIDI);

            assertThat(cle.cle().empreinte()).isEqualTo(EMPREINTE);
        }

        @Test
        @DisplayName("refusée sans l'un d'eux")
        void incomplete() {
            CleDuDestinataire cle = rsa(4096);
            assertThatThrownBy(() -> new CleEnregistree(null, cle, "admin", MIDI)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CleEnregistree(CAPITALE, null, "admin", MIDI))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CleEnregistree(CAPITALE, cle, "admin", null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CleEnregistree(CAPITALE, cle, null, MIDI)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CleEnregistree(CAPITALE, cle, " ", MIDI)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("forme de l'archive")
    class Forme {

        @Test
        @DisplayName("sans clé, en clair; avec une clé, chiffrée pour elle")
        void selonLaCle() {
            FormeDeLArchive enClair = FormeDeLArchive.de(Optional.empty());
            FormeDeLArchive chiffree = FormeDeLArchive.de(Optional.of(new CleEnregistree(CAPITALE, rsa(4096), "a", MIDI)));

            assertThat(enClair).isSameAs(FormeDeLArchive.enClair());
            assertThat(enClair.estChiffree()).isFalse();
            assertThat(enClair.destinataireEventuel()).isEmpty();
            assertThat(chiffree.estChiffree()).isTrue();
            assertThat(chiffree.destinataireEventuel()).contains(EMPREINTE);
        }

        @Test
        @DisplayName("l'écriture refuse une autre forme que celle annoncée, dans les deux sens")
        void memeForme() {
            FormeDeLArchive chiffree = new FormeDeLArchive(EMPREINTE);
            FormeDeLArchive autreCle = new FormeDeLArchive(new EmpreinteDeCle("F".repeat(40)));

            chiffree.exigerLaMemeQue(new FormeDeLArchive(EMPREINTE));
            FormeDeLArchive.enClair().exigerLaMemeQue(FormeDeLArchive.enClair());
            for (List<FormeDeLArchive> paire : List.of(List.of(chiffree, autreCle),
                    List.of(chiffree, FormeDeLArchive.enClair()), List.of(FormeDeLArchive.enClair(), chiffree))) {
                assertThatThrownBy(() -> paire.get(0).exigerLaMemeQue(paire.get(1)))
                        .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("relancez");
            }
        }
    }

    @Nested
    @DisplayName("preuve du chiffrement")
    class Preuve {

        private final EnTeteDuPaquet entete = new EnTeteDuPaquet(UUID.randomUUID(), CAPITALE, MIDI, "admin");
        private final ContenuDuPaquet contenu = new ContenuDuPaquet("124", List.of(
                new FichierDuPaquet("manifeste.json", 0, 10, new Empreinte("a".repeat(64)))),
                new Empreinte("b".repeat(64)), 10);

        @Test
        @DisplayName("un paquet chiffré garde la clé et le fichier chiffré; sa remise reste l'empreinte du ZIP")
        void chiffre() {
            ChiffrementDuPaquet chiffrement = new ChiffrementDuPaquet(EMPREINTE, new Empreinte("c".repeat(64)), 99);

            PaquetDeDonnees paquet = new PaquetDeDonnees(entete, contenu, Optional.empty(), Optional.of(chiffrement));

            assertThat(paquet.chiffrement()).contains(chiffrement);
            assertThat(paquet.remise().empreinte()).isEqualTo(new Empreinte("b".repeat(64)));
        }

        @Test
        @DisplayName("un paquet en clair n'en porte pas, même construit avec une absence nulle")
        void enClair() {
            assertThat(new PaquetDeDonnees(entete, contenu, Optional.empty()).chiffrement()).isEmpty();
            assertThat(new PaquetDeDonnees(entete, contenu, null, null).chiffrement()).isEmpty();
        }

        @Test
        @DisplayName("la clé, l'empreinte et une taille positive sont exigées")
        void incomplete() {
            Empreinte empreinte = new Empreinte("c".repeat(64));
            assertThatThrownBy(() -> new ChiffrementDuPaquet(null, empreinte, 1)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ChiffrementDuPaquet(EMPREINTE, null, 1)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ChiffrementDuPaquet(EMPREINTE, empreinte, 0))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une clé publique illisible est une règle violée, qui dit quoi corriger")
        void illisible() {
            assertThat(new ClePubliqueIllisible("refus.infrastructure.donnees.collez-cle-publique",
                    "Collez la clé publique.")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Collez la clé publique.")
                    .satisfies(refus -> assertThat(refus.motif()).isPresent());
        }
    }
}
