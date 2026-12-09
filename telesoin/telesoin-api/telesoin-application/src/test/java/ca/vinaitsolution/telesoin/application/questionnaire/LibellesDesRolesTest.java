package ca.vinaitsolution.telesoin.application.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole;
import ca.vinaitsolution.telesoin.domain.identite.RoleDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.RolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Une règle de ciblage nomme le rôle codé (« ROLE_TS_INTERVENANT »); le rôle semé dans l'établissement porte un
 * code court (« INTERVENANT »). Les libellés se rattachent donc au rôle codé repris, sans quoi l'écran ne
 * trouve aucun libellé et montre les codes — ce que la démonstration montrait.
 */
@DisplayName("Libellés des rôles, par le rôle codé qu'ils reprennent")
class LibellesDesRolesTest {

    private static final IdentifiantEtablissement CAPITALE = new IdentifiantEtablissement("CIUSSS-CAPITALE");

    private static RolesDEtablissement semes() {
        return RolesDEtablissement.semer(CAPITALE, List.of(
                ModeleDeRole.de(Role.ROLE_TS_INTERVENANT, "Intervenante ou intervenant", true),
                ModeleDeRole.de(Role.ROLE_TS_PILOTAGE, "Pilotage clinique", false)), UUID::randomUUID);
    }

    @Test
    @DisplayName("un rôle de départ se lit sous le nom du rôle codé, celui que les règles emploient")
    void parLeRoleCode() {
        LibellesDesRoles libelles = LibellesDesRoles.desRolesDeDepart(etablissement -> semes());

        assertThat(libelles.libelles(CAPITALE)).isEqualTo(Map.of(
                "ROLE_TS_INTERVENANT", "Intervenante ou intervenant",
                "ROLE_TS_PILOTAGE", "Pilotage clinique"));
    }

    @Test
    @DisplayName("un rôle personnalisé ne reprend aucun rôle codé : aucune règle ne le nomme, il n'a pas de clé")
    void personnaliseSansCle() {
        List<RoleDEtablissement> roles = new ArrayList<>(semes().roles());
        roles.add(new RoleDEtablissement(new IdentifiantRole(UUID.randomUUID()), CAPITALE, "COORDINATION",
                "Coordination de nuit", new TreeSet<>(), true, null, false, null));
        RolesDEtablissement avecPersonnalise = RolesDEtablissement.de(CAPITALE, roles);

        Map<String, String> libelles = LibellesDesRoles.desRolesDeDepart(etablissement -> avecPersonnalise)
                .libelles(CAPITALE);

        assertThat(libelles).doesNotContainKey("COORDINATION").doesNotContainValue("Coordination de nuit")
                .hasSize(2);
    }

    @Test
    @DisplayName("deux rôles qui reprennent le même rôle codé : le premier libellé vaut, la lecture n'échoue pas")
    void doublon() {
        List<RoleDEtablissement> roles = new ArrayList<>(semes().roles());
        RoleDEtablissement premier = roles.get(0);
        roles.add(new RoleDEtablissement(new IdentifiantRole(UUID.randomUUID()), CAPITALE, "INTERVENANT_BIS",
                "Doublon", premier.permissions(), true, premier.roleDeDepart(), true, null));

        Map<String, String> libelles = LibellesDesRoles.desRolesDeDepart(
                etablissement -> RolesDEtablissement.de(CAPITALE, roles)).libelles(CAPITALE);

        assertThat(libelles).containsEntry("ROLE_TS_INTERVENANT", "Intervenante ou intervenant");
    }
}
