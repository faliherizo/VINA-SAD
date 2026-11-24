package ca.vinaitsolution.telesoin.domain.journal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * FONC-S02 (ADR-0013) — chaînage d'empreintes : toute modification, suppression ou troncature du
 * journal est localisée à la première entrée en cause.
 */
@DisplayName("Chaîne d'empreintes du journal (FONC-S02)")
class ChaineDuJournalTest {

    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement EXPLOITATION = new IdentifiantEtablissement("EXPL");
    private static final Instant MAINTENANT = Instant.parse("2026-11-17T15:00:00.123456789Z");

    /** SHA-256 réel : les essais éprouvent la règle avec l'algorithme que la production emploie. */
    private static final FonctionDEmpreinte SHA256 = forme -> {
        try {
            return new Empreinte(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(forme.getBytes(StandardCharsets.UTF_8))));
        } catch (NoSuchAlgorithmException absent) {
            throw new IllegalStateException(absent);
        }
    };

    private static EntreeJournal entree(String auteur) {
        return new EntreeJournal(UUID.randomUUID(), CAPITALE, auteur,
                EnumSet.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION), ActeJournalise.CONSULTER_DOSSIER,
                new IdentifiantUsager(UUID.randomUUID()), MAINTENANT, 12, true);
    }

    private static List<MaillonDuJournal> chaine(int longueur) {
        List<MaillonDuJournal> maillons = new ArrayList<>();
        TeteDeChaine tete = TeteDeChaine.origine();
        for (int rang = 0; rang < longueur; rang++) {
            MaillonDuJournal maillon = tete.sceller(entree("inf." + rang), SHA256);
            maillons.add(maillon);
            tete = maillon.commeTete();
        }
        return maillons;
    }

    private static VerificationDeLaChaine verifier(List<MaillonDuJournal> maillons, TeteDeChaine tete) {
        VerificationDeLaChaine verification = new VerificationDeLaChaine(SHA256);
        maillons.forEach(verification::examiner);
        verification.conclure(tete);
        return verification;
    }

    private static MaillonDuJournal avecAuteur(MaillonDuJournal maillon, String auteur) {
        EntreeJournal e = maillon.entree();
        return new MaillonDuJournal(maillon.rang(), new EntreeJournal(e.identifiant(), e.etablissement(), auteur,
                e.rolesDeLAuteur(), e.acte(), e.usagerConcerne(), e.survenuA(), e.dureeMillisecondes(),
                e.reussi()), maillon.precedente(), maillon.empreinte());
    }

    @Nested
    @DisplayName("scellement")
    class Scellement {

        @Test
        @DisplayName("chaque entrée prend le rang suivant et porte l'empreinte de la précédente")
        void chainage() {
            List<MaillonDuJournal> maillons = chaine(3);

            assertThat(maillons).extracting(MaillonDuJournal::rang).containsExactly(1L, 2L, 3L);
            assertThat(maillons.getFirst().precedente()).isEqualTo(Empreinte.origine());
            assertThat(maillons.get(1).precedente()).isEqualTo(maillons.getFirst().empreinte());
            assertThat(maillons.get(2).precedente()).isEqualTo(maillons.get(1).empreinte());
            assertThat(maillons).allMatch(maillon -> maillon.estIntegre(SHA256));
        }

        @Test
        @DisplayName("la date est retenue à la microseconde, telle que la base la relira")
        void microseconde() {
            assertThat(entree("a").survenuA()).isEqualTo(Instant.parse("2026-11-17T15:00:00.123456Z"));
        }

        @Test
        @DisplayName("chaque champ compte : l'issue, la provenance, l'ordre des rôles n'en compte pas")
        void formeCanonique() {
            EntreeJournal e = entree("inf.tremblay");
            EntreeJournal refus = new EntreeJournal(e.identifiant(), CAPITALE, e.auteur(), e.rolesDeLAuteur(),
                    e.acte(), e.usagerConcerne(), e.survenuA(), e.dureeMillisecondes(), false);
            EntreeJournal rolesInverses = new EntreeJournal(e.identifiant(), CAPITALE, e.auteur(),
                    EnumSet.of(Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_INTERVENANT), e.acte(), e.usagerConcerne(),
                    e.survenuA(), e.dureeMillisecondes(), true);
            EntreeJournal sansUsager = new EntreeJournal(e.identifiant(), CAPITALE, e.auteur(), Set.of(),
                    e.acte(), null, e.survenuA(), e.dureeMillisecondes(), true);
            Empreinte origine = Empreinte.origine();

            String forme = MaillonDuJournal.formeCanonique(1, e, origine);
            assertThat(MaillonDuJournal.formeCanonique(1, refus, origine)).isNotEqualTo(forme);
            assertThat(MaillonDuJournal.formeCanonique(1, rolesInverses, origine)).isEqualTo(forme);
            assertThat(MaillonDuJournal.formeCanonique(2, e, origine)).isNotEqualTo(forme);
            assertThat(MaillonDuJournal.formeCanonique(1, e.reproduitePour(EXPLOITATION, e.identifiant()), origine))
                    .isNotEqualTo(forme);
            assertThat(MaillonDuJournal.formeCanonique(1, sansUsager, origine)).contains(";0:;");
        }

        @Test
        @DisplayName("ADR-0083 : la précision est scellée si elle existe; sans elle, la forme reste celle d'avant")
        void precision() {
            EntreeJournal e = entree("inf.tremblay");
            EntreeJournal precisee = e.precisee("Archive chiffrée OpenPGP pour la clé ABC");
            Empreinte origine = Empreinte.origine();
            String forme = MaillonDuJournal.formeCanonique(1, e, origine);

            assertThat(forme).endsWith(origine.valeur() + ";");
            assertThat(MaillonDuJournal.formeCanonique(1, precisee, origine))
                    .isEqualTo(forme + "40:Archive chiffrée OpenPGP pour la clé ABC;");
            assertThat(precisee.precisionEventuelle()).contains("Archive chiffrée OpenPGP pour la clé ABC");
            assertThat(precisee.reproduitePour(EXPLOITATION, e.identifiant()).precisionEventuelle())
                    .isEqualTo(precisee.precisionEventuelle());
            assertThat(e.precisionEventuelle()).isEmpty();
            EntreeJournal deProvenance = new EntreeJournal(e.identifiant(), CAPITALE, e.auteur(), e.rolesDeLAuteur(),
                    e.acte(), e.usagerConcerne(), e.survenuA(), e.dureeMillisecondes(), true, EXPLOITATION);
            assertThat(deProvenance.provenanceEventuelle()).contains(EXPLOITATION);
            assertThat(deProvenance.precisionEventuelle()).isEmpty();

            MaillonDuJournal scelle = TeteDeChaine.origine().sceller(precisee, SHA256);
            assertThat(scelle.estIntegre(SHA256)).isTrue();
            MaillonDuJournal altere = new MaillonDuJournal(1, e.precisee("Archive en clair"), scelle.precedente(),
                    scelle.empreinte());
            assertThat(altere.estIntegre(SHA256)).isFalse();
        }

        @Test
        @DisplayName("une précision vide ou de plus de 255 signes est refusée")
        void precisionBornee() {
            EntreeJournal e = entree("inf.tremblay");
            assertThat(e.precisee("x".repeat(EntreeJournal.PRECISION_MAXIMALE)).precisionEventuelle()).isPresent();
            assertThatThrownBy(() -> e.precisee(" ")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> e.precisee("x".repeat(EntreeJournal.PRECISION_MAXIMALE + 1)))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("vérification")
    class Verification {

        @Test
        @DisplayName("une chaîne intacte se vérifie entièrement, et sa tête est la dernière entrée")
        void intacte() {
            List<MaillonDuJournal> maillons = chaine(4);

            VerificationDeLaChaine verification = verifier(maillons, maillons.getLast().commeTete());

            assertThat(verification.rupture()).isEmpty();
            assertThat(verification.entreesVerifiees()).isEqualTo(4);
            assertThat(verification.derniereVerifiee()).isEqualTo(maillons.getLast().commeTete());
        }

        @Test
        @DisplayName("une chaîne vide se vérifie : rien n'a été scellé")
        void vide() {
            VerificationDeLaChaine verification = verifier(List.of(), TeteDeChaine.origine());

            assertThat(verification.rupture()).isEmpty();
            assertThat(verification.entreesVerifiees()).isZero();
        }

        @Test
        @DisplayName("une entrée modifiée est signalée à son rang, avec sa date")
        void contenuAltere() {
            List<MaillonDuJournal> maillons = new ArrayList<>(chaine(4));
            maillons.set(1, avecAuteur(maillons.get(1), "quelqu.un.d.autre"));

            VerificationDeLaChaine verification = verifier(maillons, maillons.getLast().commeTete());

            assertThat(verification.rupture()).hasValueSatisfying(rupture -> {
                assertThat(rupture.rang()).isEqualTo(2);
                assertThat(rupture.motif()).isEqualTo(MotifDeRupture.CONTENU_ALTERE);
                assertThat(rupture.survenuAEventuel()).contains(maillons.get(1).entree().survenuA());
            });
            assertThat(verification.entreesVerifiees()).as("arrêt à la première rupture").isEqualTo(1);
        }

        @Test
        @DisplayName("une entrée réécrite avec une empreinte recalculée rompt le chaînage de la suivante")
        void chainageRompu() {
            List<MaillonDuJournal> maillons = new ArrayList<>(chaine(3));
            MaillonDuJournal reecrit = TeteDeChaine.origine().sceller(entree("faussaire"), SHA256);
            maillons.set(0, reecrit);

            assertThat(verifier(maillons, maillons.getLast().commeTete()).rupture())
                    .hasValueSatisfying(rupture -> {
                        assertThat(rupture.rang()).isEqualTo(2);
                        assertThat(rupture.motif()).isEqualTo(MotifDeRupture.CHAINAGE_ROMPU);
                    });
        }

        @Test
        @DisplayName("une entrée supprimée est signalée à la suivante")
        void entreeManquante() {
            List<MaillonDuJournal> maillons = new ArrayList<>(chaine(4));
            maillons.remove(1);

            assertThat(verifier(maillons, maillons.getLast().commeTete()).rupture())
                    .hasValueSatisfying(rupture -> {
                        assertThat(rupture.rang()).isEqualTo(3);
                        assertThat(rupture.motif()).isEqualTo(MotifDeRupture.ENTREE_MANQUANTE);
                    });
        }

        @Test
        @DisplayName("des dernières entrées supprimées sont révélées par la tête enregistrée")
        void finTronquee() {
            List<MaillonDuJournal> maillons = chaine(4);
            TeteDeChaine enregistree = maillons.getLast().commeTete();

            assertThat(verifier(maillons.subList(0, 2), enregistree).rupture())
                    .hasValueSatisfying(rupture -> {
                        assertThat(rupture.rang()).isEqualTo(3);
                        assertThat(rupture.motif()).isEqualTo(MotifDeRupture.FIN_TRONQUEE);
                        assertThat(rupture.survenuAEventuel()).isEmpty();
                    });
        }

        @Test
        @DisplayName("après une rupture, rien n'est plus examiné, et la conclusion ne la remplace pas")
        void arretALaPremiere() {
            List<MaillonDuJournal> maillons = new ArrayList<>(chaine(3));
            maillons.set(0, avecAuteur(maillons.getFirst(), "x"));
            VerificationDeLaChaine verification = new VerificationDeLaChaine(SHA256);

            assertThat(verification.examiner(maillons.get(0))).isFalse();
            assertThat(verification.examiner(maillons.get(1))).isFalse();
            verification.conclure(maillons.getLast().commeTete());

            assertThat(verification.rupture()).map(Rupture::motif).contains(MotifDeRupture.CONTENU_ALTERE);
            assertThat(verification.rupture()).map(Rupture::rang).contains(1L);
        }
    }

    @Nested
    @DisplayName("invariants")
    class Invariants {

        @Test
        @DisplayName("une empreinte est hexadécimale; une tête, un maillon portent rang et empreintes valides")
        void refus() {
            Empreinte origine = Empreinte.origine();
            EntreeJournal e = entree("a");

            assertThat(origine.toString()).hasSize(64).containsOnlyDigits();
            assertThatThrownBy(() -> new Empreinte(null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Empreinte("XYZ")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new TeteDeChaine(-1, origine)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new TeteDeChaine(0, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new MaillonDuJournal(0, e, origine, origine))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new MaillonDuJournal(1, null, origine, origine))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new MaillonDuJournal(1, e, null, origine))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new MaillonDuJournal(1, e, origine, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("reproduite pour l'établissement visé, l'entrée y garde sa provenance")
        void reproduction() {
            EntreeJournal plateforme = new EntreeJournal(UUID.randomUUID(), EXPLOITATION, "exploitation",
                    EnumSet.of(Role.ROLE_TS_SUPER_ADMIN), ActeJournalise.ADMINISTRER_LES_MODULES, null,
                    MAINTENANT, 3, true);
            UUID copie = UUID.randomUUID();

            EntreeJournal reproduite = plateforme.reproduitePour(CAPITALE, copie);

            assertThat(reproduite.identifiant()).isEqualTo(copie);
            assertThat(reproduite.etablissement()).isEqualTo(CAPITALE);
            assertThat(reproduite.provenanceEventuelle()).contains(EXPLOITATION);
            assertThat(reproduite.auteur()).isEqualTo("exploitation");
            assertThat(plateforme.provenanceEventuelle()).isEmpty();
        }

        @Test
        @DisplayName("chaque motif de rupture dit ce qui a été constaté")
        void libelles() {
            assertThat(MotifDeRupture.values()).allSatisfy(motif -> assertThat(motif.libelle()).isNotBlank());
        }
    }
}
