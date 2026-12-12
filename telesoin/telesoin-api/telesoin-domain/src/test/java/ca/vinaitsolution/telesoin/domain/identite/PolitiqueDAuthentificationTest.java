package ca.vinaitsolution.telesoin.domain.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@DisplayName("Politique d'authentification d'un établissement (devis 18.1, 18.3, 18.5, 18.14)")
class PolitiqueDAuthentificationTest {

    private static final Duration MINUTE = Duration.ofMinutes(1);

    private static PolitiqueDAuthentification obligatoire() {
        return new PolitiqueDAuthentification(true, SeuilsDeVerrouillage.PAR_DEFAUT, MINUTE, MINUTE, MINUTE);
    }

    @Nested
    @DisplayName("connexion institutionnelle obligatoire")
    class Obligatoire {

        @ParameterizedTest
        @EnumSource(value = Role.class, names = {"ROLE_TS_INTERVENANT", "ROLE_TS_INSCRIPTION", "ROLE_TS_PILOTAGE",
                "ROLE_TS_PARC", "ROLE_TS_EXTRACTION", "ROLE_TS_ADMINISTRATION"})
        @DisplayName("refuse le mot de passe local au personnel de l'établissement")
        void personnel(Role role) {
            assertThat(obligatoire().refuseLeMotDePasseLocal(Set.of(role), false)).isTrue();
        }

        @ParameterizedTest
        @EnumSource(value = Role.class, names = {"ROLE_TS_USAGER", "ROLE_TS_PROCHE", "ROLE_TS_MILIEU_VIE",
                "ROLE_TS_SUPER_ADMIN"})
        @DisplayName("laisse entrer qui ne figure pas dans l'annuaire de l'établissement")
        void horsAnnuaire(Role role) {
            assertThat(obligatoire().refuseLeMotDePasseLocal(Set.of(role), false)).isFalse();
        }

        @Test
        @DisplayName("un accès local autorisé dispense le compte")
        void accesLocal() {
            assertThat(obligatoire().refuseLeMotDePasseLocal(Set.of(Role.ROLE_TS_ADMINISTRATION), true)).isFalse();
        }

        @Test
        @DisplayName("non obligatoire, le mot de passe local reste ouvert à tous")
        void facultative() {
            assertThat(PolitiqueDAuthentification.PAR_DEFAUT.refuseLeMotDePasseLocal(
                    Set.of(Role.ROLE_TS_INTERVENANT), false)).isFalse();
        }
    }

    @Test
    @DisplayName("le second facteur est imposé aux comptes privilégiés et aux accès locaux autorisés")
    void secondFacteurImpose() {
        assertThat(PolitiqueDAuthentification.imposeLeSecondFacteur(Set.of(Role.ROLE_TS_ADMINISTRATION), false)).isTrue();
        assertThat(PolitiqueDAuthentification.imposeLeSecondFacteur(Set.of(Role.ROLE_TS_SUPER_ADMIN), false)).isTrue();
        assertThat(PolitiqueDAuthentification.imposeLeSecondFacteur(Set.of(Role.ROLE_TS_INTERVENANT), true)).isTrue();
        assertThat(PolitiqueDAuthentification.imposeLeSecondFacteur(
                EnumSet.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE), false)).isFalse();
    }

    @Test
    @DisplayName("US-624 (Q16) : le second facteur est imposé au partenaire externe, sans dispense possible")
    void secondFacteurImposeAuPartenaire() {
        assertThat(PolitiqueDAuthentification.imposeLeSecondFacteur(Set.of(Role.ROLE_TS_PARTENAIRE), false)).isTrue();
        assertThat(PolitiqueDAuthentification.imposeSansDispense(Set.of(Role.ROLE_TS_PARTENAIRE))).isTrue();
        assertThat(PolitiqueDAuthentification.imposeSansDispense(Set.of(Role.ROLE_TS_ADMINISTRATION))).isFalse();
        assertThat(PolitiqueDAuthentification.imposeSansDispense(Set.of())).isFalse();
    }

    @Test
    @DisplayName("refuse des seuils absents ou des durées nulles ou négatives")
    void durees() {
        assertThatThrownBy(() -> new PolitiqueDAuthentification(false, null, MINUTE, MINUTE, MINUTE))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new PolitiqueDAuthentification(false, SeuilsDeVerrouillage.PAR_DEFAUT, null,
                MINUTE, MINUTE)).hasMessageContaining("inactivité");
        assertThatThrownBy(() -> new PolitiqueDAuthentification(false, SeuilsDeVerrouillage.PAR_DEFAUT, MINUTE,
                Duration.ZERO, MINUTE)).hasMessageContaining("réauthentification");
        assertThatThrownBy(() -> new PolitiqueDAuthentification(false, SeuilsDeVerrouillage.PAR_DEFAUT, MINUTE,
                MINUTE, MINUTE.negated())).hasMessageContaining("revalidation");
    }

    @Nested
    @DisplayName("seuils de verrouillage")
    class Seuils {

        @Test
        @DisplayName("bornés : de 3 à 10 échecs, de 5 minutes à 24 heures")
        void bornes() {
            assertThat(new SeuilsDeVerrouillage(3, Duration.ofMinutes(5)).echecs()).isEqualTo(3);
            assertThat(new SeuilsDeVerrouillage(10, Duration.ofHours(24)).echecs()).isEqualTo(10);
            assertThatThrownBy(() -> new SeuilsDeVerrouillage(2, Duration.ofMinutes(5))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SeuilsDeVerrouillage(11, Duration.ofMinutes(5))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SeuilsDeVerrouillage(5, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SeuilsDeVerrouillage(5, Duration.ofMinutes(4))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SeuilsDeVerrouillage(5, Duration.ofHours(25))).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un compte se verrouille au seuil de l'établissement, pour la durée qu'il fixe")
        void verrouillageParametre() {
            Instant maintenant = Instant.parse("2026-11-18T14:00:00Z");
            CompteUtilisateur compte = CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture("inf.essai", null,
                    new IdentifiantEtablissement("SQ-AT"), "Infirmière", Set.of(Role.ROLE_TS_INTERVENANT), "$2a$",
                    false), maintenant);
            SeuilsDeVerrouillage seuils = new SeuilsDeVerrouillage(3, Duration.ofMinutes(30));
            compte.constaterUnEchec(maintenant, seuils);
            compte.constaterUnEchec(maintenant, seuils);
            assertThat(compte.estVerrouilleA(maintenant)).isFalse();
            compte.constaterUnEchec(maintenant, seuils);
            assertThat(compte.estVerrouilleA(maintenant.plus(Duration.ofMinutes(29)))).isTrue();
            assertThat(compte.estVerrouilleA(maintenant.plus(Duration.ofMinutes(30)))).isFalse();
        }
    }
}
