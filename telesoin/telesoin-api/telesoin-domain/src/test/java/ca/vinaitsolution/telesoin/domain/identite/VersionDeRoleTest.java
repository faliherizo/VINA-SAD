package ca.vinaitsolution.telesoin.domain.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.time.Instant;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Versions publiées d'un rôle et mouvements d'attribution (FONC-T05)")
class VersionDeRoleTest {

    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantRole ID = new IdentifiantRole(new UUID(1, 1));
    private static final SignatureDeVersion SIGNATURE = new SignatureDeVersion("admin.gim", Instant.EPOCH);
    private static final RoleDEtablissement LIAISON = new RoleDEtablissement(ID, GIM, "LIAISON", "Liaison",
            new TreeSet<>(Set.of("b.lire", "a.lire")), true, null, true, PorteeDuRole.ETABLISSEMENT);

    @Nested
    @DisplayName("publication")
    class Publication {

        @Test
        @DisplayName("la première version porte le numéro 1 et fige le rôle tel qu'il est, avec sa signature")
        void premiere() {
            VersionDeRole version = VersionDeRole.publier(LIAISON, null, SIGNATURE);

            assertThat(version.numero()).isEqualTo(1);
            assertThat(version.role()).isEqualTo(ID);
            assertThat(version.code()).isEqualTo("LIAISON");
            assertThat(version.libelle()).isEqualTo("Liaison");
            assertThat(version.permissions()).containsExactly("a.lire", "b.lire");
            assertThat(version.actif()).isTrue();
            assertThat(version.portee()).isEqualTo(PorteeDuRole.ETABLISSEMENT);
            assertThat(version.signature()).isEqualTo(SIGNATURE);
            assertThat(version.decrit(LIAISON)).isTrue();
        }

        @Test
        @DisplayName("la suivante prend le numéro d'après; les permissions figées ne se modifient pas")
        void suivante() {
            VersionDeRole premiere = VersionDeRole.publier(LIAISON, null, SIGNATURE);
            VersionDeRole seconde = VersionDeRole.publier(LIAISON.activer(false), premiere, SIGNATURE);

            assertThat(seconde.numero()).isEqualTo(2);
            assertThat(seconde.actif()).isFalse();
            assertThatThrownBy(() -> seconde.permissions().add("c.lire"))
                    .isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        @DisplayName("sans permissions déclarées, la version n'en accorde aucune")
        void sansPermissions() {
            assertThat(new VersionDeRole(ID, 1, "LIAISON", "Liaison", null, true, PorteeDuRole.EQUIPE, SIGNATURE)
                    .permissions()).isEmpty();
        }
    }

    @Nested
    @DisplayName("comparaison au rôle courant")
    class Comparaison {

        private final VersionDeRole version = VersionDeRole.publier(LIAISON, null, SIGNATURE);

        @Test
        @DisplayName("tout changement de contenu rend la version périmée")
        void changements() {
            assertThat(version.decrit(new RoleDEtablissement(new IdentifiantRole(new UUID(2, 2)), GIM, "LIAISON",
                    "Liaison", LIAISON.permissions(), true, null, true))).as("autre rôle").isFalse();
            assertThat(version.decrit(new RoleDEtablissement(ID, GIM, "AUTRE", "Liaison", LIAISON.permissions(), true,
                    null, true))).as("code").isFalse();
            assertThat(version.decrit(LIAISON.redefinir("Liaison SAD", LIAISON.permissions()))).as("libellé").isFalse();
            assertThat(version.decrit(LIAISON.redefinir("Liaison", Set.of("a.lire")))).as("permissions").isFalse();
            assertThat(version.decrit(LIAISON.activer(false))).as("activation").isFalse();
            assertThat(version.decrit(LIAISON.porter(PorteeDuRole.EQUIPE))).as("portée").isFalse();
        }
    }

    @Nested
    @DisplayName("invariantes")
    class Invariantes {

        @Test
        @DisplayName("une version porte son rôle, sa portée, sa signature, un numéro ≥ 1, un code et un libellé")
        void refus() {
            assertThatThrownBy(() -> new VersionDeRole(null, 1, "LIAISON", "L", new TreeSet<>(), true, PorteeDuRole.EQUIPE,
                    SIGNATURE)).isInstanceOf(RoleInvalide.class);
            assertThatThrownBy(() -> new VersionDeRole(ID, 1, "LIAISON", "L", new TreeSet<>(), true, PorteeDuRole.EQUIPE,
                    null)).isInstanceOf(RoleInvalide.class);
            assertThatThrownBy(() -> new VersionDeRole(ID, 1, "LIAISON", "L", new TreeSet<>(), true, null, SIGNATURE))
                    .isInstanceOf(RoleInvalide.class);
            assertThatThrownBy(() -> new VersionDeRole(ID, 0, "LIAISON", "L", new TreeSet<>(), true, PorteeDuRole.EQUIPE,
                    SIGNATURE)).isInstanceOf(RoleInvalide.class).hasMessageContaining("à partir de 1");
            assertThatThrownBy(() -> new VersionDeRole(ID, 1, "x", "L", new TreeSet<>(), true, PorteeDuRole.EQUIPE,
                    SIGNATURE)).isInstanceOf(RoleInvalide.class).hasMessageContaining("Code de rôle");
            assertThatThrownBy(() -> new VersionDeRole(ID, 1, "LIAISON", null, new TreeSet<>(), true, PorteeDuRole.EQUIPE,
                    SIGNATURE)).isInstanceOf(RoleInvalide.class).hasMessageContaining("libellé");
            assertThatThrownBy(() -> new VersionDeRole(ID, 1, "LIAISON", " ", new TreeSet<>(), true, PorteeDuRole.EQUIPE,
                    SIGNATURE)).isInstanceOf(RoleInvalide.class).hasMessageContaining("libellé");
        }

        @Test
        @DisplayName("un mouvement porte son rôle, un compte et sa signature")
        void mouvement() {
            MouvementDAttribution retrait = new MouvementDAttribution(ID, "inf.liaison", false, SIGNATURE);
            assertThat(retrait.attribution()).isFalse();
            assertThat(retrait.compte()).isEqualTo("inf.liaison");
            assertThatThrownBy(() -> new MouvementDAttribution(null, "c", true, SIGNATURE))
                    .isInstanceOf(RoleInvalide.class);
            assertThatThrownBy(() -> new MouvementDAttribution(ID, null, true, SIGNATURE))
                    .isInstanceOf(RoleInvalide.class);
            assertThatThrownBy(() -> new MouvementDAttribution(ID, " ", true, SIGNATURE))
                    .isInstanceOf(RoleInvalide.class);
            assertThatThrownBy(() -> new MouvementDAttribution(ID, "c", true, null))
                    .isInstanceOf(RoleInvalide.class);
        }

        @Test
        @DisplayName("une signature dit qui et quand; la plateforme signe ce qu'elle publie d'elle-même")
        void signature() {
            assertThat(SignatureDeVersion.plateforme(Instant.EPOCH))
                    .isEqualTo(new SignatureDeVersion("plateforme", Instant.EPOCH));
            assertThatThrownBy(() -> new SignatureDeVersion(null, Instant.EPOCH)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SignatureDeVersion(" ", Instant.EPOCH)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SignatureDeVersion("admin", null)).isInstanceOf(RegleMetierViolee.class);
        }
    }
}
