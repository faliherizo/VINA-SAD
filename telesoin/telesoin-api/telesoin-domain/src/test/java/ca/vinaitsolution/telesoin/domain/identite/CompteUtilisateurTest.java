package ca.vinaitsolution.telesoin.domain.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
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

/**
 * Compte d'accès.
 *
 * <p>Deux propriétés y sont éprouvées plus soigneusement que les autres, parce qu'elles ne se
 * rattrapent pas :
 *
 * <ul>
 *   <li>le <strong>verrouillage est temporaire</strong>. Définitif, il transformerait une tentative
 *       d'intrusion en déni de service contre la personne visée, qui ne pourrait plus travailler ;</li>
 *   <li>l'<strong>identité métier</strong> se distingue de l'identifiant de connexion. C'est elle
 *       qui permet à un usager d'ouvrir une session sous un nom lisible tout en étant reconnu par le
 *       domaine comme le titulaire de son dossier — un UUID.</li>
 * </ul>
 */
@DisplayName("Compte d'accès")
class CompteUtilisateurTest {

    private static final IdentifiantEtablissement SQ_CN = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-08-19T12:00:00Z");
    private static final String EMPREINTE = "$2a$12$empreinte-factice-pour-les-essais";

    private static CompteUtilisateur compte(Set<Role> roles) {
        return CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture("Inf.Tremblay", null, SQ_CN,
                "Julie Tremblay", roles, EMPREINTE, false), MAINTENANT);
    }

    private static CompteUtilisateur compte() {
        return compte(EnumSet.of(Role.ROLE_TS_INTERVENANT));
    }

    @Nested
    @DisplayName("Ouverture")
    class Ouverture {

        @Test
        @DisplayName("normalise l'identifiant de connexion : la casse ne crée pas deux comptes")
        void identifiantNormalise() {
            assertThat(compte().identifiant()).isEqualTo("inf.tremblay");
        }

        @Test
        @DisplayName("à défaut d'identité métier, elle vaut l'identifiant de connexion")
        void identiteMetierParDefaut() {
            assertThat(compte().identifiantMetier()).isEqualTo("inf.tremblay");
        }

        @Test
        @DisplayName("l'usager se connecte sous un nom lisible et agit sous l'identité de sa fiche")
        void identiteMetierDistincte() {
            CompteUtilisateur usager = CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(
                    "louise.tremblay", "11111111-1111-4111-8111-111111111111", SQ_CN,
                    "Louise Tremblay", EnumSet.of(Role.ROLE_TS_USAGER), EMPREINTE, false),
                    MAINTENANT);

            assertThat(usager.identifiant()).isEqualTo("louise.tremblay");
            assertThat(usager.identifiantMetier())
                    .isEqualTo("11111111-1111-4111-8111-111111111111");
        }

        @Test
        @DisplayName("exige un établissement : sans lui, aucune lecture ne serait cloisonnée")
        void etablissementObligatoire() {
            assertThatThrownBy(() -> CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(
                    "sans.etablissement", null, null, "Sans établissement",
                    EnumSet.of(Role.ROLE_TS_INTERVENANT), EMPREINTE, false), MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("cloisonnées");
        }

        @Test
        @DisplayName("refuse un compte sans rôle, sans nom, sans identifiant ou sans empreinte")
        void champsObligatoires() {
            assertThatThrownBy(() -> compte(EnumSet.noneOf(Role.class)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("entièrement vide");

            assertThatThrownBy(() -> CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(
                    "  ", null, SQ_CN, "X", EnumSet.of(Role.ROLE_TS_USAGER), EMPREINTE, false),
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class);

            assertThatThrownBy(() -> CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(
                    "x", null, SQ_CN, " ", EnumSet.of(Role.ROLE_TS_USAGER), EMPREINTE, false),
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class);

            assertThatThrownBy(() -> CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(
                    "x", null, SQ_CN, "X", EnumSet.of(Role.ROLE_TS_USAGER), " ", false),
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Verrouillage")
    class Verrouillage {

        @Test
        @DisplayName("se verrouille au cinquième échec consécutif, et pas avant")
        void verrouillageApresCinqEchecs() {
            CompteUtilisateur compte = compte();

            for (int essai = 1; essai < CompteUtilisateur.ECHECS_AVANT_VERROUILLAGE; essai++) {
                compte.constaterUnEchec(MAINTENANT);
                assertThat(compte.peutSeConnecterA(MAINTENANT)).as("essai %d", essai).isTrue();
            }

            compte.constaterUnEchec(MAINTENANT);
            assertThat(compte.peutSeConnecterA(MAINTENANT)).isFalse();
        }

        @Test
        @DisplayName("le verrou expire : une intrusion ne prive pas la personne de son outil")
        void verrouTemporaire() {
            CompteUtilisateur compte = compte();
            for (int essai = 0; essai < CompteUtilisateur.ECHECS_AVANT_VERROUILLAGE; essai++) {
                compte.constaterUnEchec(MAINTENANT);
            }

            assertThat(compte.estVerrouilleA(MAINTENANT)).isTrue();
            assertThat(compte.estVerrouilleA(
                    MAINTENANT.plus(CompteUtilisateur.DUREE_DE_VERROUILLAGE))).isFalse();
        }

        @Test
        @DisplayName("une connexion réussie oublie les échecs")
        void connexionReussieOublieLesEchecs() {
            CompteUtilisateur compte = compte();
            compte.constaterUnEchec(MAINTENANT);
            compte.constaterUnEchec(MAINTENANT);

            compte.constaterUneConnexion(MAINTENANT.plusSeconds(10));

            assertThat(compte.echecsConsecutifs()).isZero();
            assertThat(compte.derniereConnexion()).contains(MAINTENANT.plusSeconds(10));
            assertThat(compte.verrouilleJusqua()).isEmpty();
        }

        @Test
        @DisplayName("un compte désactivé ne se connecte pas, même avec le bon mot de passe")
        void compteDesactive() {
            CompteUtilisateur compte = compte();
            compte.desactiver();

            assertThat(compte.peutSeConnecterA(MAINTENANT)).isFalse();

            compte.reactiver();
            assertThat(compte.peutSeConnecterA(MAINTENANT)).isTrue();
        }
    }

    @Nested
    @DisplayName("Mot de passe")
    class MotDePasse {

        @Test
        @DisplayName("le changer lève le drapeau « à changer » et libère le verrou")
        void changementDeMotDePasse() {
            CompteUtilisateur compte = CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(
                    "agent", null, SQ_CN, "Agent", EnumSet.of(Role.ROLE_TS_INSCRIPTION),
                    EMPREINTE, true), MAINTENANT);
            for (int essai = 0; essai < CompteUtilisateur.ECHECS_AVANT_VERROUILLAGE; essai++) {
                compte.constaterUnEchec(MAINTENANT);
            }

            compte.changerLeMotDePasse("$2a$12$nouvelle", MAINTENANT.plus(Duration.ofMinutes(1)));

            assertThat(compte.empreinteMotDePasse()).isEqualTo("$2a$12$nouvelle");
            assertThat(compte.motDePasseAChanger()).isFalse();
            assertThat(compte.peutSeConnecterA(MAINTENANT.plus(Duration.ofMinutes(1)))).isTrue();
        }

        @Test
        @DisplayName("une empreinte vide ne remplace pas un mot de passe")
        void empreinteVideRefusee() {
            assertThatThrownBy(() -> compte().changerLeMotDePasse("  ", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Reconstitution")
    class Reconstitution {

        @Test
        @DisplayName("rend l'état exact qui avait été persisté")
        void reconstitutionFidele() {
            CompteUtilisateur compte = CompteUtilisateur.reconstituer("agent", "agent", SQ_CN,
                    "Agent", EnumSet.of(Role.ROLE_TS_INSCRIPTION), MAINTENANT,
                    new CompteUtilisateur.EtatPersiste(EMPREINTE, false, 3,
                            MAINTENANT.plusSeconds(60), MAINTENANT.minusSeconds(60), true));

            assertThat(compte.estActif()).isFalse();
            assertThat(compte.echecsConsecutifs()).isEqualTo(3);
            assertThat(compte.motDePasseAChanger()).isTrue();
            assertThat(compte.verrouilleJusqua()).contains(MAINTENANT.plusSeconds(60));
            assertThat(compte.roles()).containsExactly(Role.ROLE_TS_INSCRIPTION);
            assertThat(compte.creeA()).isEqualTo(MAINTENANT);
            assertThat(compte.nomAffichage()).isEqualTo("Agent");
            assertThat(compte.etablissement()).isEqualTo(SQ_CN);
        }
    }

    @Nested
    @DisplayName("Locataire")
    class LocataireDuSysteme {

        @Test
        @DisplayName("se suspend sans perdre ses données, et se réactive")
        void suspensionReversible() {
            Locataire locataire = Locataire.raccorder(SQ_CN, "Santé Québec Capitale-Nationale",
                    "Capitale-Nationale", MAINTENANT);

            assertThat(locataire.estActif()).isTrue();
            assertThat(locataire.nom()).isEqualTo("Santé Québec Capitale-Nationale");
            assertThat(locataire.region()).isEqualTo("Capitale-Nationale");
            assertThat(locataire.raccordeA()).isEqualTo(MAINTENANT);

            locataire.suspendre();
            assertThat(locataire.estActif()).isFalse();

            locataire.reactiver();
            assertThat(locataire.estActif()).isTrue();
        }

        @Test
        @DisplayName("exige un identifiant et un nom")
        void champsObligatoires() {
            assertThatThrownBy(() -> Locataire.raccorder(null, "Nom", null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Locataire.raccorder(SQ_CN, " ", null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("au bon endroit");
        }

        @Test
        @DisplayName("se reconstitue tel qu'il a été persisté")
        void reconstitution() {
            assertThatCode(() -> {
                Locataire locataire = Locataire.reconstituer(SQ_CN, "Nom", "Région", MAINTENANT,
                        false);
                assertThat(locataire.identifiant()).isEqualTo(SQ_CN);
                assertThat(locataire.estActif()).isFalse();
            }).doesNotThrowAnyException();
        }
    }
}
