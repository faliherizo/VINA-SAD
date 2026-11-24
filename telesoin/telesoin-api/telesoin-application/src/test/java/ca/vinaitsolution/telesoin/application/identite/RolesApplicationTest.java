package ca.vinaitsolution.telesoin.application.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.IncompatibilitesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.RolesEnMemoire;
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
import ca.vinaitsolution.telesoin.domain.identite.VersionDeRole;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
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

    /** Doublure fidèle aux ports : insertion ou mise à jour, versions et mouvements en ajout seul. */
    private final RolesEnMemoire depot = new RolesEnMemoire();
    private final DepotRolesDEtablissement depotRoles = depot;
    private final DepotAttributionsDeRoles depotAttributions = depot;
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2026-11-17T15:00:00Z"), ZoneOffset.UTC);

    private final DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes()
            .avec(compte("inf.liaison", GIM))
            .avec(compte("inf.ailleurs", BSL));
    private final AtomicLong compteur = new AtomicLong();
    private final ChargementDesRoles chargement =
            new ChargementDesRoles(MODELES, depotRoles, () -> new UUID(9, compteur.incrementAndGet()), HORLOGE);
    private final GererLesRoles gerer = new GererLesRoles(chargement, depotAttributions, comptes, CATALOGUE,
            new IncompatibilitesEnMemoire());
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
        assertThat(depot.ecritures()).as("aucun rôle semé pour l'exploitation").isZero();
    }

    @Test
    @DisplayName("FONC-T05 : chaque changement d'un rôle publie une version signée; l'historique se lit du plus récent")
    void historiqueDesVersions() {
        UUID liaison = creerLiaison();
        gerer.modifier(ADMINISTRATION, liaison, new GererLesRoles.Composition(null, "Liaison", Set.of(REFERENTIELS, ROLES)));
        gerer.porter(ADMINISTRATION, liaison, PorteeDuRole.EQUIPE);
        gerer.desactiver(ADMINISTRATION, liaison);
        gerer.modifier(ADMINISTRATION, liaison, new GererLesRoles.Composition(null, "Liaison", Set.of(REFERENTIELS, ROLES)));

        GererLesRoles.VueHistorique historique = gerer.historique(ADMINISTRATION, liaison);

        assertThat(historique.code()).isEqualTo("LIAISON");
        assertThat(historique.role()).isEqualTo(liaison.toString());
        assertThat(historique.versions()).as("une recomposition identique ne publie rien")
                .extracting(GererLesRoles.VueVersion::numero).containsExactly(4, 3, 2, 1);
        GererLesRoles.VueVersion premiere = historique.versions().getLast();
        assertThat(premiere.libelle()).isEqualTo("Infirmière de liaison");
        assertThat(premiere.permissions()).containsExactly(REFERENTIELS);
        assertThat(premiere.actif()).isTrue();
        assertThat(premiere.portee()).isEqualTo("ETABLISSEMENT");
        assertThat(premiere.signePar()).isEqualTo("admin.gim");
        assertThat(premiere.signeLe()).isEqualTo(HORLOGE.instant());
        GererLesRoles.VueVersion derniere = historique.versions().getFirst();
        assertThat(derniere.libelle()).isEqualTo("Liaison");
        assertThat(derniere.permissions()).containsExactly(ROLES, REFERENTIELS);
        assertThat(derniere.portee()).isEqualTo("EQUIPE");
        assertThat(derniere.actif()).isFalse();
    }

    @Test
    @DisplayName("FONC-T05 : les rôles de départ semés sont signés par la plateforme; un réalignement en publie la suite")
    void versionsDesRolesDeDepart() {
        UUID intervenant = UUID.fromString(gerer.lister(ADMINISTRATION).get(1).id());
        assertThat(gerer.historique(ADMINISTRATION, intervenant).versions()).singleElement()
                .satisfies(version -> assertThat(version.signePar()).isEqualTo("plateforme"));

        new ChargementDesRoles(List.of(ModeleDeRole.de(Role.ROLE_TS_INTERVENANT, "Intervenant", true, REFERENTIELS)),
                depotRoles, () -> new UUID(9, compteur.incrementAndGet()), HORLOGE).charger(GIM);

        assertThat(depot.versions(GIM, new IdentifiantRole(intervenant)))
                .extracting(VersionDeRole::numero, version -> version.signature().par(), VersionDeRole::permissions)
                .containsExactly(tuple(1, "plateforme", Set.of()), tuple(2, "plateforme", Set.of(REFERENTIELS)));
        assertThat(depot.mouvements(GIM, new IdentifiantRole(intervenant))).isEmpty();
    }

    /** Dépôt où un autre fil sème l'établissement juste avant notre écriture, qui heurte alors l'unicité. */
    private static final class SemeEnConcurrence extends RolesEnMemoire {
        private final boolean autreFilASeme;
        private boolean premiere = true;

        SemeEnConcurrence(boolean autreFilASeme) {
            this.autreFilASeme = autreFilASeme;
        }

        @Override
        public void enregistrer(RolesDEtablissement aEnregistrer, ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion signature) {
            if (premiere) {
                premiere = false;
                if (autreFilASeme) {
                    super.enregistrer(RolesDEtablissement.semer(aEnregistrer.etablissement(), MODELES,
                            () -> UUID.randomUUID()), signature);
                }
                throw new IllegalStateException("unicité du code de rôle");
            }
            super.enregistrer(aEnregistrer, signature);
        }
    }

    @Test
    @DisplayName("deux semailles simultanées : la seconde lit les rôles semés par la première au lieu d'échouer")
    void semaillesConcurrentes() {
        SemeEnConcurrence concurrent = new SemeEnConcurrence(true);

        RolesDEtablissement roles = new ChargementDesRoles(MODELES, concurrent, UUID::randomUUID, HORLOGE).charger(GIM);

        assertThat(roles.roles()).hasSize(MODELES.size());
        assertThat(roles.roles()).extracting(RoleDEtablissement::id)
                .containsExactlyInAnyOrderElementsOf(concurrent.roles(GIM).stream().map(RoleDEtablissement::id).toList());
    }

    @Test
    @DisplayName("un échec d'écriture sans semailles concurrentes remonte tel quel")
    void echecReel() {
        ChargementDesRoles chargementEnEchec =
                new ChargementDesRoles(MODELES, new SemeEnConcurrence(false), UUID::randomUUID, HORLOGE);

        assertThatThrownBy(() -> chargementEnEchec.charger(GIM)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("FONC-T05 : attributions et retraits effectifs sont inscrits et signés; un geste sans effet ne l'est pas")
    void historiqueDesAttributions() {
        UUID liaison = creerLiaison();
        gerer.attribuer(ADMINISTRATION, liaison, "inf.liaison");
        gerer.attribuer(ADMINISTRATION, liaison, "inf.liaison");
        gerer.retirer(ADMINISTRATION, liaison, "inf.liaison");
        gerer.retirer(ADMINISTRATION, liaison, "inf.liaison");

        List<GererLesRoles.VueMouvement> mouvements = gerer.historique(ADMINISTRATION, liaison).mouvements();
        assertThat(mouvements)
                .extracting(GererLesRoles.VueMouvement::compte, GererLesRoles.VueMouvement::attribution,
                        GererLesRoles.VueMouvement::signePar)
                .containsExactly(tuple("inf.liaison", false, "admin.gim"), tuple("inf.liaison", true, "admin.gim"));
        assertThat(mouvements.getFirst().signeLe()).isEqualTo(HORLOGE.instant());
    }

    @Test
    @DisplayName("FONC-T05 : l'historique se refuse sans la permission, et ne lit pas le rôle d'un autre établissement")
    void historiqueReserve() {
        UUID liaison = creerLiaison();
        assertThatThrownBy(() -> gerer.historique(en("inf.liaison", Role.ROLE_TS_INTERVENANT), liaison))
                .isInstanceOf(AccesRefuse.class);
        ContexteAutorisation ailleurs = new ContexteAutorisation("admin.bsl", BSL, Set.of(),
                EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
        assertThatThrownBy(() -> gerer.historique(ailleurs, liaison)).isInstanceOf(RessourceIntrouvable.class);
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
        assertThat(depot.comptesAyant(GIM, new IdentifiantRole(liaison))).isEmpty();
        assertThat(depot.mouvements(GIM, new IdentifiantRole(liaison))).isEmpty();
    }

    @Test
    @DisplayName("une permission ajoutée à un modèle atteint les rôles de départ déjà semés; le personnalisé reste tel quel")
    void alignementSurLesModeles() {
        UUID liaison = creerLiaison();
        int ecrituresAvant = depot.ecritures();
        List<ModeleDeRole> enrichis = List.of(
                ModeleDeRole.de(Role.ROLE_TS_ADMINISTRATION, "Administration", true, REFERENTIELS, ROLES),
                ModeleDeRole.de(Role.ROLE_TS_INTERVENANT, "Intervenant", true, REFERENTIELS));
        ChargementDesRoles apresLivraison = new ChargementDesRoles(enrichis, depotRoles, () -> new UUID(9, compteur.incrementAndGet()),
                HORLOGE);

        RolesDEtablissement roles = apresLivraison.charger(GIM);

        assertThat(roles.roles()).filteredOn(role -> role.roleDeDepart() == Role.ROLE_TS_INTERVENANT)
                .singleElement().extracting(RoleDEtablissement::permissions).asInstanceOf(
                        org.assertj.core.api.InstanceOfAssertFactories.collection(String.class))
                .containsExactly(REFERENTIELS);
        assertThat(roles.role(new IdentifiantRole(liaison)).permissions()).containsExactly(REFERENTIELS);
        assertThat(depot.ecritures()).as("un seul enregistrement, pour le rôle changé").isEqualTo(ecrituresAvant + 1);
        apresLivraison.charger(GIM);
        assertThat(depot.ecritures()).as("rien à aligner : aucune écriture").isEqualTo(ecrituresAvant + 1);
    }
}
