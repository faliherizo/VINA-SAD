package ca.vinaitsolution.telesoin.domain.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Ce qu'un compte refuse d'être à son ouverture.
 *
 * <p>Chacun de ces refus évite une même situation : un compte livré à quelqu'un qui, en se
 * connectant, ne trouve rien — ni écran, ni explication. Un compte sans rôle ouvre une application
 * vide ; un compte sans établissement n'a aucune cloison ; un compte sans empreinte ne s'ouvre
 * jamais. Dans les trois cas, la personne conclut à une panne et appelle le soutien, alors que
 * l'erreur est à la création.
 */
@DisplayName("Invariantes du compte utilisateur")
class InvariantesDuCompteTest {

    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");
    private static final Instant T0 = Instant.parse("2026-08-18T12:00:00Z");
    private static final Set<Role> ROLES = Set.of(Role.ROLE_TS_INTERVENANT);

    private static CompteUtilisateur.Ouverture ouverture(String identifiant,
            String identifiantMetier, IdentifiantEtablissement etablissement, String nomAffichage,
            Set<Role> roles, String empreinte) {
        return new CompteUtilisateur.Ouverture(identifiant, identifiantMetier, etablissement,
                nomAffichage, roles, empreinte, false);
    }

    @Test
    @DisplayName("il exige un identifiant de connexion, nul comme vide")
    void exigeUnIdentifiant() {
        assertThatThrownBy(() -> CompteUtilisateur.ouvrir(
                ouverture(null, null, CIUSSS, "Louise Tremblay", ROLES, "argon2"), T0))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("identifiant");
        assertThatThrownBy(() -> CompteUtilisateur.ouvrir(
                ouverture("  ", null, CIUSSS, "Louise Tremblay", ROLES, "argon2"), T0))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("il appartient à un établissement : sans lui, rien ne cloisonne ses lectures")
    void exigeUnEtablissement() {
        assertThatThrownBy(() -> CompteUtilisateur.ouvrir(
                ouverture("inf.tremblay", null, null, "Louise Tremblay", ROLES, "argon2"), T0))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("cloisonnées");
    }

    @Test
    @DisplayName("il porte un nom affiché, nul comme vide")
    void exigeUnNomAffiche() {
        assertThatThrownBy(() -> CompteUtilisateur.ouvrir(
                ouverture("inf.tremblay", null, CIUSSS, null, ROLES, "argon2"), T0))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("nom affiché");
        assertThatThrownBy(() -> CompteUtilisateur.ouvrir(
                ouverture("inf.tremblay", null, CIUSSS, "  ", ROLES, "argon2"), T0))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("un compte sans rôle est refusé plutôt que livré vide")
    void exigeAuMoinsUnRole() {
        assertThatThrownBy(() -> CompteUtilisateur.ouvrir(
                ouverture("inf.tremblay", null, CIUSSS, "Louise Tremblay", null, "argon2"), T0))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("sans rôle");
        assertThatThrownBy(() -> CompteUtilisateur.ouvrir(
                ouverture("inf.tremblay", null, CIUSSS, "Louise Tremblay", Set.of(), "argon2"), T0))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("un compte sans empreinte de mot de passe ne s'ouvre pas")
    void exigeUneEmpreinte() {
        assertThatThrownBy(() -> CompteUtilisateur.ouvrir(
                ouverture("inf.tremblay", null, CIUSSS, "Louise Tremblay", ROLES, null), T0))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("empreinte");
        assertThatThrownBy(() -> CompteUtilisateur.ouvrir(
                ouverture("inf.tremblay", null, CIUSSS, "Louise Tremblay", ROLES, "  "), T0))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("sans identifiant métier distinct, celui de connexion en tient lieu")
    void identifiantMetierParDefaut() {
        /*
         * L'identifiant métier est celui du dossier de l'établissement ; tous les comptes n'en ont
         * pas. Le laisser vide obligerait chaque écran à traiter le cas, et afficherait un blanc
         * dans la colonne où l'équipe cherche la personne.
         */
        for (String metier : new String[] {null, "   "}) {
            CompteUtilisateur compte = CompteUtilisateur.ouvrir(
                    ouverture("  INF.Tremblay  ", metier, CIUSSS, " Louise Tremblay ", ROLES,
                            "argon2"), T0);

            assertThat(compte.identifiant())
                    .as("l'identifiant de connexion est normalisé : la casse d'une saisie ne doit "
                            + "pas créer deux comptes")
                    .isEqualTo("inf.tremblay");
            assertThat(compte.identifiantMetier()).isEqualTo("inf.tremblay");
            assertThat(compte.nomAffichage()).isEqualTo("Louise Tremblay");
        }

        CompteUtilisateur avecMetier = CompteUtilisateur.ouvrir(
                ouverture("inf.tremblay", "E-12345", CIUSSS, "Louise Tremblay", ROLES, "argon2"),
                T0);
        assertThat(avecMetier.identifiantMetier()).isEqualTo("E-12345");
    }

    @Test
    @DisplayName("une empreinte vide ne remplace pas un mot de passe")
    void empreinteVideRefusee() {
        // Acceptée, elle laisserait un compte dont aucun mot de passe ne peut plus être vérifié :
        // ni l'ancien, ni un nouveau. Le compte deviendrait inaccessible sans le dire.
        CompteUtilisateur compte = CompteUtilisateur.ouvrir(
                ouverture("inf.tremblay", null, CIUSSS, "Louise Tremblay", ROLES, "argon2"), T0);

        assertThatThrownBy(() -> compte.changerLeMotDePasse(null, T0))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> compte.changerLeMotDePasse("   ", T0))
                .isInstanceOf(RegleMetierViolee.class);

        compte.changerLeMotDePasse("argon2-nouveau", T0);
        assertThat(compte.empreinteMotDePasse()).isEqualTo("argon2-nouveau");
        assertThat(compte.motDePasseAChanger())
                .as("un mot de passe initial est connu de deux personnes ; il cesse de l'être ici")
                .isFalse();
    }
}
