package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.identite.GererLesComptes;
import ca.vinaitsolution.telesoin.application.identite.OuvrirUneSession;
import ca.vinaitsolution.telesoin.application.tenant.GererLesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * US-101 — un seul registre des établissements, de l'inscription à la connexion.
 *
 * <p>Non-régression des défauts D-5 : deux registres coexistaient. Le super-administrateur
 * inscrivait et suspendait dans l'un, la connexion lisait l'autre. Un établissement suspendu
 * continuait d'ouvrir des sessions, et un établissement nouvellement inscrit n'en ouvrait aucune.
 * Ces essais passent par les vrais cas d'utilisation, sur la vraie base.
 */
@DisplayName("Registre unique des établissements sur PostgreSQL")
class RegistreUniqueSurPostgresTest extends SurPostgresReel {

    private static final String MOT_DE_PASSE = "MotDePasseAssezLong1";

    @Autowired private GererLesEtablissements registre;
    @Autowired private GererLesComptes comptes;
    @Autowired private OuvrirUneSession ouvrirUneSession;
    @Autowired private DepotEtablissements etablissements;

    private static ContexteAutorisation exploitant() {
        return new ContexteAutorisation("exploitation", IdentifiantEtablissement.capitaleNationale(),
                Set.of(), EnumSet.of(Role.ROLE_TS_SUPER_ADMIN));
    }

    /** Inscrit un établissement par le registre, puis y ouvre un compte d'intervenante. */
    private String etablissementAvecUnCompte(String code) {
        registre.inscrire(exploitant(), new GererLesEtablissements.Inscription(code, "Santé Québec " + code));
        ContexteAutorisation administration = new ContexteAutorisation("admin." + code,
                new IdentifiantEtablissement(code), Set.of(), EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
        String identifiant = "inf." + code.toLowerCase();
        comptes.creer(administration, new GererLesComptes.Creation(identifiant, "Intervenante",
                Set.of(Role.ROLE_TS_INTERVENANT.name()), MOT_DE_PASSE));
        return identifiant;
    }

    private static String code() {
        return "SQ-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    @Test
    @DisplayName("un établissement inscrit par le super-admin ouvre des sessions à ses comptes")
    void inscritPuisConnecte() {
        String compte = etablissementAvecUnCompte(code());

        assertThat(ouvrirUneSession.executer(new OuvrirUneSession.Identifiants(compte, MOT_DE_PASSE)))
                .isNotNull();
    }

    @Test
    @DisplayName("suspendu par le super-admin, il n'ouvre plus de session; réactivé, il en rouvre")
    void suspenduPuisReactive() {
        String code = code();
        String compte = etablissementAvecUnCompte(code);
        var identifiants = new OuvrirUneSession.Identifiants(compte, MOT_DE_PASSE);

        registre.suspendre(exploitant(), code);
        assertThatThrownBy(() -> ouvrirUneSession.executer(identifiants))
                .isInstanceOf(AccesRefuse.class);

        registre.reactiver(exploitant(), code);
        assertThat(ouvrirUneSession.executer(identifiants)).isNotNull();
    }

    @Test
    @DisplayName("les établissements de démonstration gardent leur vrai nom, pas leur code")
    void migrationSansPerte() {
        // Le changelog 028 avait inscrit chaque établissement avec son code pour nom; la fusion
        // rétablit le nom que portait le locataire, celui qu'affiche l'écran de connexion.
        assertThat(etablissements.parIdentifiant(IdentifiantEtablissement.capitaleNationale())
                .orElseThrow().nom()).contains("Capitale-Nationale");
        assertThat(etablissements.parIdentifiant(IdentifiantEtablissement.abitibiTemiscamingue())
                .orElseThrow().nom()).contains("Abitibi-Témiscamingue");
    }
}
