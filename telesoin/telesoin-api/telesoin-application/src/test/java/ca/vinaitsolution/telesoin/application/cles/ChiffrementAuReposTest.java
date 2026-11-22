package ca.vinaitsolution.telesoin.application.cles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ServiceDeClesEnMemoire;
import ca.vinaitsolution.telesoin.domain.cles.CleDetruite;
import ca.vinaitsolution.telesoin.domain.cles.EvenementDeCle;
import ca.vinaitsolution.telesoin.domain.cles.NatureDEvenementDeCle;
import ca.vinaitsolution.telesoin.domain.cles.RegistreDesCles;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Chiffrement au repos en enveloppe et cycle de vie de la clé maîtresse (Devis 16.8, 16.10, 22.4; ADR-0060).
 */
@DisplayName("Chiffrement au repos et cycle de vie des clés (ADR-0060)")
class ChiffrementAuReposTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement AILLEURS = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final ContexteAutorisation EXPLOITATION = new ContexteAutorisation("exploitation", ICI, Set.of(),
            Set.of(Role.ROLE_TS_SUPER_ADMIN));
    private static final byte[] CLAIR = "Plaie au talon, pansement aux deux jours".getBytes(StandardCharsets.UTF_8);

    /** Registre en mémoire, fidèle au dépôt : en ajout seul, dans l'ordre. */
    private static final class Registre implements RegistreDesCles {
        final List<EvenementDeCle> evenements = new ArrayList<>();

        @Override
        public void consigner(EvenementDeCle evenement) {
            evenements.add(evenement);
        }

        @Override
        public List<EvenementDeCle> historique(IdentifiantEtablissement etablissement) {
            return evenements.stream().filter(evenement -> evenement.etablissement().equals(etablissement)).toList();
        }
    }

    private final ServiceDeClesEnMemoire service = new ServiceDeClesEnMemoire();
    private final Registre registre = new Registre();
    private final GererLesCles cles = new GererLesCles(service, registre, Clock.fixed(MAINTENANT, ZoneOffset.UTC),
            UUID::randomUUID);
    private final ChiffrerAuRepos chiffrement = new ChiffrerAuRepos(service, cles, new SecureRandom());

    @Nested
    @DisplayName("Chiffrement en enveloppe")
    class Enveloppe {

        @Test
        @DisplayName("le chiffré ne contient pas le clair, se relit, et deux chiffrements du même clair diffèrent")
        void allerRetour() {
            byte[] chiffre = chiffrement.chiffrer(ICI, CLAIR);

            assertThat(new String(chiffre, StandardCharsets.ISO_8859_1)).doesNotContain("Plaie au talon");
            assertThat(chiffrement.dechiffrer(ICI, chiffre)).isEqualTo(CLAIR);
            assertThat(chiffrement.chiffrer(ICI, CLAIR)).isNotEqualTo(chiffre);
        }

        @Test
        @DisplayName("la première clé se consigne générée, une seule fois")
        void generation() {
            chiffrement.chiffrer(ICI, CLAIR);
            chiffrement.chiffrer(ICI, CLAIR);

            assertThat(registre.historique(ICI)).singleElement().satisfies(evenement -> {
                assertThat(evenement.nature()).isEqualTo(NatureDEvenementDeCle.GENEREE);
                assertThat(evenement.versionDeCle()).isNotBlank();
            });
        }

        @Test
        @DisplayName("un chiffré altéré, tronqué, étranger ou d'un autre établissement est refusé")
        void integrite() {
            byte[] chiffre = chiffrement.chiffrer(ICI, CLAIR);
            byte[] altere = chiffre.clone();
            altere[altere.length - 1] ^= 1;

            assertThatThrownBy(() -> chiffrement.dechiffrer(ICI, altere)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("altéré");
            assertThatThrownBy(() -> chiffrement.dechiffrer(ICI, java.util.Arrays.copyOf(chiffre, 10)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("tronqué");
            assertThatThrownBy(() -> chiffrement.dechiffrer(ICI, "PDF-1.7 pas un chiffré".getBytes(
                    StandardCharsets.US_ASCII))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("pas un chiffré");
            assertThatThrownBy(() -> chiffrement.dechiffrer(AILLEURS, chiffre)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Cycle de vie")
    class CycleDeVie {

        @Test
        @DisplayName("après une rotation, l'ancien chiffré se relit et le nouveau emploie la nouvelle version")
        void rotation() {
            byte[] avant = chiffrement.chiffrer(ICI, CLAIR);

            GererLesCles.VueEvenement pivotee = cles.pivoter(EXPLOITATION, ICI, "Rotation annuelle");
            byte[] apres = chiffrement.chiffrer(ICI, CLAIR);

            assertThat(pivotee.nature()).isEqualTo("PIVOTEE");
            assertThat(pivotee.par()).isEqualTo("exploitation");
            assertThat(chiffrement.dechiffrer(ICI, avant)).isEqualTo(CLAIR);
            assertThat(chiffrement.dechiffrer(ICI, apres)).isEqualTo(CLAIR);
            assertThat(cles.registre(EXPLOITATION, ICI)).extracting(GererLesCles.VueEvenement::nature)
                    .containsExactly("GENEREE", "PIVOTEE");
        }

        @Test
        @DisplayName("l'effacement cryptographique rend tout illisible, une seule fois, et interdit tout nouveau chiffrement")
        void effacementCryptographique() {
            byte[] chiffre = chiffrement.chiffrer(ICI, CLAIR);

            cles.effacer(ICI, "exploitation");
            cles.effacer(ICI, "exploitation");

            assertThatThrownBy(() -> chiffrement.dechiffrer(ICI, chiffre)).isInstanceOf(CleDetruite.class);
            assertThatThrownBy(() -> chiffrement.chiffrer(ICI, CLAIR)).isInstanceOf(CleDetruite.class);
            assertThatThrownBy(() -> cles.pivoter(EXPLOITATION, ICI, "Trop tard"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("détruite");
            assertThat(registre.historique(ICI)).extracting(EvenementDeCle::nature)
                    .containsExactly(NatureDEvenementDeCle.GENEREE, NatureDEvenementDeCle.DETRUITE);
        }

        @Test
        @DisplayName("sans clé jamais générée, ni effacement ni rotation : rien n'est créé au coffre")
        void rienADetruire() {
            cles.effacer(AILLEURS, "exploitation");
            assertThat(registre.historique(AILLEURS)).isEmpty();
            assertThatThrownBy(() -> cles.pivoter(EXPLOITATION, AILLEURS, "Rotation"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("rien à pivoter");
        }

        @Test
        @DisplayName("refus par défaut : seule l'exploitation consulte le registre et fait pivoter la clé")
        void refusParDefaut() {
            ContexteAutorisation pilote = new ContexteAutorisation("pilote", ICI, Set.of(),
                    Set.of(Role.ROLE_TS_PILOTAGE));
            assertThatThrownBy(() -> cles.registre(pilote, ICI)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> cles.pivoter(pilote, ICI, "Rotation")).isInstanceOf(AccesRefuse.class);
        }
    }
}
