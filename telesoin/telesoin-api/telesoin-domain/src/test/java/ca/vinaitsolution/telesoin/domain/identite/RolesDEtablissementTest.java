package ca.vinaitsolution.telesoin.domain.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Rôles d'établissement et permissions (DYN-04, ADR-0007)")
class RolesDEtablissementTest {

    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final String TRAITER = "telesurveillance.alertes.traiter";
    private static final String CONSULTER = "telesurveillance.alertes.consulter";

    private static final CatalogueDesPermissions CATALOGUE = CatalogueDesPermissions.depuis(CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("plateforme", "1", Set.of(), Set.of("plateforme"), true)
                    .avecPermissions("etablissements.gerer", "modules.gerer", "journal.consulter"),
            DescripteurDeModule.declarer("telesurveillance", "1", Set.of("plateforme"), Set.of("alerte"), false)
                    .avecPermissions("alertes.traiter", "alertes.consulter"))));

    private static final List<ModeleDeRole> MODELES = List.of(
            ModeleDeRole.de(Role.ROLE_TS_INTERVENANT, "Intervenant", true, TRAITER, CONSULTER),
            ModeleDeRole.de(Role.ROLE_TS_PILOTAGE, "Pilotage", true, CONSULTER));

    private final AtomicLong compteur = new AtomicLong();
    private final Supplier<UUID> identifiants = () -> new UUID(3, compteur.incrementAndGet());

    private RolesDEtablissement semes() {
        return RolesDEtablissement.semer(GIM, MODELES, identifiants);
    }

    private IdentifiantRole nouvelId() {
        return new IdentifiantRole(identifiants.get());
    }

    @Nested
    @DisplayName("contexte d'autorisation")
    class Contexte {

        private final ContexteAutorisation intervenante = new ContexteAutorisation("inf", GIM, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT));

        @Test
        @DisplayName("non résolues, les permissions se déduisent des rôles de départ cités")
        void nonResolues() {
            assertThat(intervenante.permissionsResolues()).isFalse();
            assertThat(intervenante.permissions()).isNull();
            assertThat(intervenante.possedePermission(TRAITER, Role.ROLE_TS_INTERVENANT)).isTrue();
            assertThat(intervenante.possedePermission(TRAITER, Role.ROLE_TS_PILOTAGE)).isFalse();
        }

        @Test
        @DisplayName("résolues, seule la permission décide — le rôle codé n'y suffit plus, ni n'y est nécessaire")
        void resolues() {
            ContexteAutorisation sansPermission = intervenante.avecPermissions(Set.of(CONSULTER));
            assertThat(sansPermission.possedePermission(TRAITER, Role.ROLE_TS_INTERVENANT)).isFalse();
            assertThatThrownBy(() -> sansPermission.exigerPermission(TRAITER, Role.ROLE_TS_INTERVENANT))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining(TRAITER);

            ContexteAutorisation roleSurMesure = new ContexteAutorisation("x", GIM, Set.of(), Set.of())
                    .avecPermissions(Set.of(TRAITER));
            roleSurMesure.exigerPermission(TRAITER, Role.ROLE_TS_INTERVENANT);
            assertThat(new ContexteAutorisation("x", GIM, Set.of(), Set.of()).avecPermissions(null).permissions())
                    .isEmpty();
        }
    }

    @Nested
    @DisplayName("rôles")
    class Roles {

        @Test
        @DisplayName("les rôles de départ reprennent les modèles, en tête de liste")
        void semence() {
            RolesDEtablissement roles = semes().creer(nouvelId(), "AAA_PERSONNALISE", "Personnalisé", Set.of(), CATALOGUE);

            assertThat(roles.roles()).extracting(RoleDEtablissement::code)
                    .containsExactly("INTERVENANT", "PILOTAGE", "AAA_PERSONNALISE");
            RoleDEtablissement intervenant = roles.roles().getFirst();
            assertThat(intervenant.estDeDepart()).isTrue();
            assertThat(intervenant.depart()).contains(Role.ROLE_TS_INTERVENANT);
            assertThat(intervenant.permissions()).containsExactly(CONSULTER, TRAITER);
            assertThat(intervenant.consommeLicence()).isTrue();
            assertThat(roles.etablissement()).isEqualTo(GIM);
        }

        @Test
        @DisplayName("une personne cumule ses rôles de départ et ses rôles attribués, actifs seulement")
        void permissionsDUnePersonne() {
            IdentifiantRole surMesure = nouvelId();
            RolesDEtablissement roles = semes().creer(surMesure, "LIAISON", "Infirmière de liaison", Set.of(TRAITER), CATALOGUE);

            assertThat(roles.permissionsDe(Set.of(Role.ROLE_TS_PILOTAGE), Set.of())).containsExactly(CONSULTER);
            assertThat(roles.permissionsDe(Set.of(Role.ROLE_TS_PILOTAGE), Set.of(surMesure)))
                    .containsExactly(CONSULTER, TRAITER);
            assertThat(roles.desactiver(surMesure).permissionsDe(Set.of(Role.ROLE_TS_PILOTAGE), Set.of(surMesure)))
                    .containsExactly(CONSULTER);
            assertThat(roles.permissionsDe(Set.of(), Set.of())).isEmpty();
        }

        @Test
        @DisplayName("un rôle personnalisé se modifie, se désactive et se réactive")
        void personnalise() {
            IdentifiantRole id = nouvelId();
            RolesDEtablissement roles = semes().creer(id, "LIAISON", "Liaison", Set.of(CONSULTER), CATALOGUE)
                    .modifier(id, " Infirmière de liaison ", Set.of(CONSULTER, TRAITER), CATALOGUE);

            assertThat(roles.role(id).libelle()).isEqualTo("Infirmière de liaison");
            assertThat(roles.role(id).permissions()).containsExactly(CONSULTER, TRAITER);
            assertThat(roles.desactiver(id).role(id).actif()).isFalse();
            assertThat(roles.desactiver(id).reactiver(id).role(id).actif()).isTrue();
        }

        @Test
        @DisplayName("refuse : code pris, permission inconnue ou réservée à l'exploitation, rôle de départ modifié")
        void refus() {
            RolesDEtablissement roles = semes();
            IdentifiantRole intervenant = roles.roles().getFirst().id();

            assertThatThrownBy(() -> roles.creer(nouvelId(), "INTERVENANT", "Doublon", Set.of(), CATALOGUE))
                    .isInstanceOf(RoleInvalide.class).hasMessageContaining("existe déjà");
            assertThatThrownBy(() -> roles.creer(nouvelId(), "X1", "X", Set.of("inventee.droit"), CATALOGUE))
                    .hasMessageContaining("« inventee.droit » n'existe pas");
            assertThatThrownBy(() -> roles.creer(nouvelId(), "X1", "X", Set.of("plateforme.modules.gerer"), CATALOGUE))
                    .as("aucun rôle d'établissement n'active de module").isInstanceOf(RoleInvalide.class);
            assertThatThrownBy(() -> roles.modifier(intervenant, "X", Set.of(), CATALOGUE))
                    .hasMessageContaining("rôle de départ");
            assertThatThrownBy(() -> roles.desactiver(intervenant)).hasMessageContaining("rôle de départ");
            assertThatThrownBy(() -> roles.role(nouvelId())).isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("déclarations")
    class Declarations {

        @Test
        @DisplayName("le catalogue offre les permissions des modules, moins celles de l'exploitation")
        void catalogue() {
            assertThat(CATALOGUE.composables())
                    .containsExactly("plateforme.journal.consulter", CONSULTER, TRAITER);
        }

        @Test
        @DisplayName("code en majuscules, libellé, identifiant et établissement obligatoires")
        void invariants() {
            IdentifiantRole id = nouvelId();
            assertThatThrownBy(() -> new RoleDEtablissement(id, GIM, "minuscule", "L", null, true, null, true))
                    .hasMessageContaining("Code de rôle invalide");
            assertThatThrownBy(() -> new RoleDEtablissement(id, GIM, null, "L", null, true, null, true))
                    .isInstanceOf(RoleInvalide.class);
            assertThatThrownBy(() -> new RoleDEtablissement(id, GIM, "A", "L", null, true, null, true))
                    .as("deux caractères au moins").isInstanceOf(RoleInvalide.class);
            assertThatThrownBy(() -> new RoleDEtablissement(id, GIM, "AB", " ", null, true, null, true))
                    .hasMessageContaining("libellé");
            assertThatThrownBy(() -> new RoleDEtablissement(id, GIM, "AB", null, null, true, null, true))
                    .isInstanceOf(RoleInvalide.class);
            assertThatThrownBy(() -> new RoleDEtablissement(null, GIM, "AB", "L", null, true, null, true))
                    .isInstanceOf(RoleInvalide.class);
            assertThatThrownBy(() -> new RoleDEtablissement(id, null, "AB", "L", null, true, null, true))
                    .isInstanceOf(RoleInvalide.class);
            assertThatThrownBy(() -> new IdentifiantRole(null)).isInstanceOf(RoleInvalide.class);
            assertThat(new RoleDEtablissement(id, GIM, "AB", "L", null, true, null, true).permissions()).isEmpty();
            assertThat(new RoleDEtablissement(id, GIM, "AB", "L", null, true, null, true).depart()).isEmpty();
            assertThatThrownBy(() -> new ModeleDeRole("AB", " ", Role.ROLE_TS_PARC, null, true))
                    .isInstanceOf(RoleInvalide.class);
            assertThatThrownBy(() -> new ModeleDeRole("AB", "L", null, null, true)).isInstanceOf(RoleInvalide.class);
            assertThatThrownBy(() -> new ModeleDeRole("AB", null, Role.ROLE_TS_PARC, null, true))
                    .isInstanceOf(RoleInvalide.class);
            assertThat(new ModeleDeRole("AB", "L", Role.ROLE_TS_PARC, null, true).permissions()).isEmpty();
            assertThat(ModeleDeRole.de(Role.ROLE_TS_MILIEU_VIE, "Milieu", true).code()).isEqualTo("MILIEU_VIE");
            assertThatThrownBy(() -> RolesDEtablissement.de(null, List.of())).isInstanceOf(RoleInvalide.class);
            assertThat(RolesDEtablissement.de(GIM, null).roles()).isEmpty();
            assertThat(new TreeSet<>(semes().roles().get(1).permissions())).containsExactly(CONSULTER);
        }
    }
}
