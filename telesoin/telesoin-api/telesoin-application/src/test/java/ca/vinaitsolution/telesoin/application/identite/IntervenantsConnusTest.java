package ca.vinaitsolution.telesoin.application.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Le personnel proposé aux écrans qui nomment un compte (US-635, ADR-0239) : dès trois caractères, dix au plus,
 * dans l'établissement de la personne, sans l'usager, son proche, un partenaire ni le personnel d'un milieu de vie.
 */
@DisplayName("Intervenants proposés dès trois caractères")
class IntervenantsConnusTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement AILLEURS = new IdentifiantEtablissement("SQ-AT");
    private static final Instant MAINTENANT = Instant.parse("2026-12-12T15:00:00Z");

    private DepotsEnMemoire.Comptes comptes;
    private IntervenantsConnus intervenants;
    private final ContexteAutorisation pilote = new ContexteAutorisation("dr.gagnon", ICI, Set.of(),
            Set.of(Role.ROLE_TS_PILOTAGE));

    @BeforeEach
    void preparer() {
        CompteUtilisateur partie = compte("inf.partie", "Hélène Gagnon", ICI, Role.ROLE_TS_INTERVENANT);
        partie.desactiver();
        comptes = new DepotsEnMemoire.Comptes()
                .avec(compte("inf.gagnon", "Émilie Gagnon", ICI, Role.ROLE_TS_INTERVENANT))
                .avec(compte("adm.gagnon", "Marc Gagnon", ICI, Role.ROLE_TS_ADMINISTRATION))
                .avec(compte("usager.gagnon", "Jean Gagnon", ICI, Role.ROLE_TS_USAGER))
                .avec(compte("proche.gagnon", "Lise Gagnon", ICI, Role.ROLE_TS_PROCHE))
                .avec(compte("part.gagnon", "Paul Gagnon", ICI, Role.ROLE_TS_PARTENAIRE))
                .avec(compte("rpa.gagnon", "Rita Gagnon", ICI, Role.ROLE_TS_MILIEU_VIE))
                .avec(partie);
        intervenants = new IntervenantsConnus(comptes);
    }

    @Test
    @DisplayName("seul le personnel actif est proposé, par ordre alphabétique, accents et casse ignorés")
    void personnelActif() {
        assertThat(intervenants.chercher(pilote, "GAGNON"))
                .containsExactly(new IntervenantsConnus.IntervenantPropose("inf.gagnon", "Émilie Gagnon"),
                        new IntervenantsConnus.IntervenantPropose("adm.gagnon", "Marc Gagnon"));
        assertThat(intervenants.chercher(pilote, " emil ")).extracting(IntervenantsConnus.IntervenantPropose::identifiant)
                .containsExactly("inf.gagnon");
        assertThat(intervenants.chercher(pilote, "adm.")).extracting(IntervenantsConnus.IntervenantPropose::identifiant)
                .containsExactly("adm.gagnon");
    }

    @Test
    @DisplayName("en deçà de trois caractères, rien n'est proposé — au serveur aussi")
    void tropCourt() {
        assertThat(intervenants.chercher(pilote, "ga")).isEmpty();
        assertThat(intervenants.chercher(pilote, "  ga  ")).isEmpty();
        assertThat(intervenants.chercher(pilote, null)).isEmpty();
    }

    @Test
    @DisplayName("la liste s'arrête à dix propositions")
    void limitee() {
        IntStream.range(0, 12).forEach(rang -> comptes.avec(
                compte("inf.equipe" + rang, "Équipe %02d".formatted(rang), ICI, Role.ROLE_TS_INTERVENANT)));

        assertThat(intervenants.chercher(pilote, "equipe")).hasSize(IntervenantsConnus.PROPOSITIONS_MAXIMUM)
                .first().extracting(IntervenantsConnus.IntervenantPropose::nom).isEqualTo("Équipe 00");
    }

    @Test
    @DisplayName("un compte d'un autre établissement n'est jamais proposé")
    void cloisonnee() {
        comptes.avec(compte("inf.autre", "Nadia Gagnon", AILLEURS, Role.ROLE_TS_INTERVENANT));

        assertThat(intervenants.chercher(pilote, "gagnon"))
                .extracting(IntervenantsConnus.IntervenantPropose::identifiant).doesNotContain("inf.autre");
    }

    @Test
    @DisplayName("l'administration des champs d'exercice ouvre aussi la recherche, par permission résolue")
    void parPermission() {
        ContexteAutorisation exercice = new ContexteAutorisation("perso", ICI, Set.of(), Set.of())
                .avecPermissions(Set.of(IntervenantsConnus.ADMINISTRER_L_EXERCICE));
        ContexteAutorisation rattachements = new ContexteAutorisation("perso", ICI, Set.of(), Set.of())
                .avecPermissions(Set.of(IntervenantsConnus.GERER_LES_RATTACHEMENTS));

        assertThat(intervenants.chercher(exercice, "gagnon")).hasSize(2);
        assertThat(intervenants.chercher(rattachements, "gagnon")).hasSize(2);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"ROLE_TS_USAGER", "ROLE_TS_PROCHE", "ROLE_TS_INTERVENANT",
            "ROLE_TS_PARC", "ROLE_TS_PARTENAIRE", "ROLE_TS_MILIEU_VIE"})
    @DisplayName("qui n'administre aucun de ces écrans ne parcourt pas le personnel")
    void refusee(Role role) {
        ContexteAutorisation contexte = new ContexteAutorisation("qui", ICI, Set.of(), Set.of(role));

        assertThatThrownBy(() -> intervenants.chercher(contexte, "gagnon")).isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("des permissions résolues sans l'une des deux refusent, même avec un rôle de départ")
    void permissionsResoluesSansLesDeux() {
        ContexteAutorisation contexte = new ContexteAutorisation("qui", ICI, Set.of(),
                Set.of(Role.ROLE_TS_ADMINISTRATION)).avecPermissions(Set.of("prise-en-charge.taches.gerer"));

        assertThatThrownBy(() -> intervenants.chercher(contexte, "gagnon")).isInstanceOf(AccesRefuse.class);
    }

    private static CompteUtilisateur compte(String identifiant, String nom, IdentifiantEtablissement etablissement,
                                            Role role) {
        return CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, etablissement, nom,
                Set.of(role), "empreinte", false), MAINTENANT);
    }
}
