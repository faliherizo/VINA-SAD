package ca.vinaitsolution.telesoin.application.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotAttributionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.DepotRolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.PorteeDuRole;
import ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole;
import ca.vinaitsolution.telesoin.domain.identite.RoleDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.RoleInvalide;
import ca.vinaitsolution.telesoin.domain.identite.RolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import java.time.Instant;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Rôles d'établissement : composition, attribution, résolution (US-204)")
class RolesApplicationTest {

    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantEtablissement BSL = new IdentifiantEtablissement("SQ-BSL");
    private static final String REFERENTIELS = "referentiel.referentiels.administrer";
    private static final String ROLES = "identite.roles.administrer";

    private static final CatalogueDesPermissions CATALOGUE = CatalogueDesPermissions.depuis(CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("referentiel", "1", Set.of(), Set.of("referentiel"), true)
                    .avecPermissions("referentiels.administrer"),
            DescripteurDeModule.declarer("identite", "1", Set.of("referentiel"), Set.of("identite"), true)
                    .avecPermissions("roles.administrer"))));

    private static final List<ModeleDeRole> MODELES = List.of(
            ModeleDeRole.de(Role.ROLE_TS_ADMINISTRATION, "Administration", true, REFERENTIELS, ROLES),
            ModeleDeRole.de(Role.ROLE_TS_INTERVENANT, "Intervenant", true));

    /** Doubles fidèles aux ports : insertion ou mise à jour, aucune suppression de rôle. */
    private final Map<String, Map<UUID, RoleDEtablissement>> roles = new HashMap<>();
    private final Map<String, Set<IdentifiantRole>> attributions = new HashMap<>();
    private final int[] ecritures = {0};
    private final DepotRolesDEtablissement depotRoles = new DepotRolesDEtablissement() {
        @Override
        public List<RoleDEtablissement> roles(IdentifiantEtablissement etablissement) {
            return List.copyOf(roles.getOrDefault(etablissement.code(), Map.of()).values());
        }

        @Override
        public void enregistrer(RolesDEtablissement aEnregistrer) {
            ecritures[0]++;
            Map<UUID, RoleDEtablissement> parId = roles.computeIfAbsent(aEnregistrer.etablissement().code(), cle -> new HashMap<>());
            aEnregistrer.roles().forEach(role -> parId.put(role.id().valeur(), role));
        }
    };
    private final DepotAttributionsDeRoles depotAttributions = new DepotAttributionsDeRoles() {
        @Override
        public Set<IdentifiantRole> rolesDe(IdentifiantEtablissement etablissement, String compte) {
            return Set.copyOf(attributions.getOrDefault(etablissement.code() + "/" + compte, Set.of()));
        }

        @Override
        public Set<String> comptesAyant(IdentifiantEtablissement etablissement, IdentifiantRole role) {
            return attributions.entrySet().stream()
                    .filter(entree -> entree.getKey().startsWith(etablissement.code() + "/") && entree.getValue().contains(role))
                    .map(entree -> entree.getKey().substring(etablissement.code().length() + 1))
                    .collect(Collectors.toSet());
        }

        @Override
        public void attribuer(IdentifiantEtablissement etablissement, String compte, IdentifiantRole role) {
            attributions.computeIfAbsent(etablissement.code() + "/" + compte, cle -> new HashSet<>()).add(role);
        }

        @Override
        public void retirer(IdentifiantEtablissement etablissement, String compte, IdentifiantRole role) {
            attributions.getOrDefault(etablissement.code() + "/" + compte, new HashSet<>()).remove(role);
        }
    };

    private final DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes()
            .avec(compte("inf.liaison", GIM))
            .avec(compte("inf.ailleurs", BSL));
    private final AtomicLong compteur = new AtomicLong();
    private final ChargementDesRoles chargement =
            new ChargementDesRoles(MODELES, depotRoles, () -> new UUID(9, compteur.incrementAndGet()));
    private final GererLesRoles gerer = new GererLesRoles(chargement, depotAttributions, comptes, CATALOGUE);
    private final ResoudreLesPermissions resoudre = new ResoudreLesPermissions(chargement, depotAttributions);

    private static CompteUtilisateur compte(String identifiant, IdentifiantEtablissement etablissement) {
        return CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, etablissement, identifiant,
                Set.of(Role.ROLE_TS_INTERVENANT), "empreinte", false), Instant.EPOCH);
    }

    private static ContexteAutorisation en(String qui, Role... roles) {
        return new ContexteAutorisation(qui, GIM, Set.of(), roles.length == 0 ? Set.of() : EnumSet.copyOf(List.of(roles)));
    }

    private static final ContexteAutorisation ADMINISTRATION = en("admin.gim", Role.ROLE_TS_ADMINISTRATION);

    private UUID creerLiaison() {
        return UUID.fromString(gerer.creer(ADMINISTRATION,
                new GererLesRoles.Composition("LIAISON", "Infirmière de liaison", Set.of(REFERENTIELS))).id());
    }

    @Test
    @DisplayName("liste les rôles de départ, puis les rôles personnalisés et leurs titulaires")
    void lister() {
        UUID liaison = creerLiaison();
        gerer.attribuer(ADMINISTRATION, liaison, "inf.liaison");

        List<GererLesRoles.VueRole> vues = gerer.lister(ADMINISTRATION);
        assertThat(vues).extracting(GererLesRoles.VueRole::code).containsExactly("ADMINISTRATION", "INTERVENANT", "LIAISON");
        assertThat(vues.getFirst().deDepart()).isTrue();
        assertThat(vues.getFirst().comptes()).isEmpty();
        assertThat(vues.getLast().comptes()).containsExactly("inf.liaison");
        assertThat(gerer.permissionsComposables(ADMINISTRATION)).containsExactly(ROLES, REFERENTIELS);
    }

    @Test
    @DisplayName("un rôle personnalisé attribué donne sa permission à qui n'a pas le rôle codé; retiré, il la reprend")
    void attributionEtResolution() {
        UUID liaison = creerLiaison();
        ContexteAutorisation intervenante = en("inf.liaison", Role.ROLE_TS_INTERVENANT);

        assertThat(resoudre.resoudre(intervenante).possedePermission(REFERENTIELS)).isFalse();
        gerer.attribuer(ADMINISTRATION, liaison, "inf.liaison");
        assertThat(resoudre.resoudre(intervenante).permissions()).containsExactly(REFERENTIELS);

        gerer.desactiver(ADMINISTRATION, liaison);
        assertThat(resoudre.resoudre(intervenante).permissions()).as("rôle désactivé : plus de permission").isEmpty();
        gerer.reactiver(ADMINISTRATION, liaison);
        gerer.retirer(ADMINISTRATION, liaison, "inf.liaison");
        assertThat(resoudre.resoudre(intervenante).permissions()).isEmpty();
    }

    @Test
    @DisplayName("FONC-T01 : restreint à l'équipe, le rôle limite sa permission dans le contexte résolu")
    void portee() {
        UUID liaison = creerLiaison();
        gerer.attribuer(ADMINISTRATION, liaison, "inf.liaison");
        ContexteAutorisation intervenante = en("inf.liaison", Role.ROLE_TS_INTERVENANT);
        assertThat(resoudre.resoudre(intervenante).estLimiteeALEquipe(REFERENTIELS)).isFalse();

        assertThat(gerer.porter(ADMINISTRATION, liaison, PorteeDuRole.EQUIPE).portee()).isEqualTo("EQUIPE");
        ContexteAutorisation resolue = resoudre.resoudre(intervenante);
        assertThat(resolue.possedePermission(REFERENTIELS)).isTrue();
        assertThat(resolue.estLimiteeALEquipe(REFERENTIELS)).isTrue();
        assertThat(gerer.lister(ADMINISTRATION)).extracting(GererLesRoles.VueRole::portee)
                .containsExactly("ETABLISSEMENT", "ETABLISSEMENT", "EQUIPE");

        assertThat(gerer.porter(ADMINISTRATION, liaison, PorteeDuRole.ETABLISSEMENT).portee()).isEqualTo("ETABLISSEMENT");
        assertThat(resoudre.resoudre(intervenante).estLimiteeALEquipe(REFERENTIELS)).isFalse();
        assertThatThrownBy(() -> gerer.porter(en("inf.liaison", Role.ROLE_TS_INTERVENANT), liaison, PorteeDuRole.EQUIPE))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("un rôle personnalisé se recompose; l'administration résolue garde ses permissions de départ")
    void modifier() {
        UUID liaison = creerLiaison();
        assertThat(gerer.modifier(ADMINISTRATION, liaison, new GererLesRoles.Composition(null, "Liaison",
                Set.of(REFERENTIELS, ROLES))).permissions()).containsExactly(ROLES, REFERENTIELS);

        ContexteAutorisation resolue = resoudre.resoudre(ADMINISTRATION);
        assertThat(resolue.permissions()).containsExactlyInAnyOrder(ROLES, REFERENTIELS);
        assertThat(gerer.lister(resolue)).hasSize(3);
    }

    @Test
    @DisplayName("le super-administrateur garde des permissions non résolues : il n'a pas de rôle d'établissement")
    void superAdministrateur() {
        ContexteAutorisation exploitant = en("exploitation", Role.ROLE_TS_SUPER_ADMIN);
        assertThat(resoudre.resoudre(exploitant).permissionsResolues()).isFalse();
        assertThat(roles).as("aucun rôle semé pour l'exploitation").isEmpty();
    }

    @Test
    @DisplayName("refuse : s'attribuer un rôle, un compte d'un autre établissement, un rôle de départ, sans permission")
    void refus() {
        UUID liaison = creerLiaison();
        UUID intervenant = UUID.fromString(gerer.lister(ADMINISTRATION).get(1).id());

        assertThatThrownBy(() -> gerer.attribuer(ADMINISTRATION, liaison, "admin.gim"))
                .isInstanceOf(RoleInvalide.class).hasMessageContaining("à soi-même");
        assertThatThrownBy(() -> gerer.attribuer(ADMINISTRATION, liaison, "inf.ailleurs"))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> gerer.attribuer(ADMINISTRATION, liaison, "inconnu"))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> gerer.attribuer(ADMINISTRATION, intervenant, "inf.liaison"))
                .isInstanceOf(RoleInvalide.class).hasMessageContaining("rôle de départ");
        assertThatThrownBy(() -> gerer.lister(en("inf.liaison", Role.ROLE_TS_INTERVENANT)))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.lister(en("admin.gim", Role.ROLE_TS_ADMINISTRATION).avecPermissions(Set.of())))
                .as("résolu sans la permission, le rôle codé ne suffit plus").isInstanceOf(AccesRefuse.class);
        assertThat(attributions).isEmpty();
    }

    @Test
    @DisplayName("une permission ajoutée à un modèle atteint les rôles de départ déjà semés; le personnalisé reste tel quel")
    void alignementSurLesModeles() {
        UUID liaison = creerLiaison();
        int ecrituresAvant = ecritures[0];
        List<ModeleDeRole> enrichis = List.of(
                ModeleDeRole.de(Role.ROLE_TS_ADMINISTRATION, "Administration", true, REFERENTIELS, ROLES),
                ModeleDeRole.de(Role.ROLE_TS_INTERVENANT, "Intervenant", true, REFERENTIELS));
        ChargementDesRoles apresLivraison = new ChargementDesRoles(enrichis, depotRoles, () -> new UUID(9, compteur.incrementAndGet()));

        RolesDEtablissement roles = apresLivraison.charger(GIM);

        assertThat(roles.roles()).filteredOn(role -> role.roleDeDepart() == Role.ROLE_TS_INTERVENANT)
                .singleElement().extracting(RoleDEtablissement::permissions).asInstanceOf(
                        org.assertj.core.api.InstanceOfAssertFactories.collection(String.class))
                .containsExactly(REFERENTIELS);
        assertThat(roles.role(new IdentifiantRole(liaison)).permissions()).containsExactly(REFERENTIELS);
        assertThat(ecritures[0]).as("un seul enregistrement, pour le rôle changé").isEqualTo(ecrituresAvant + 1);
        apresLivraison.charger(GIM);
        assertThat(ecritures[0]).as("rien à aligner : aucune écriture").isEqualTo(ecrituresAvant + 1);
    }
}
