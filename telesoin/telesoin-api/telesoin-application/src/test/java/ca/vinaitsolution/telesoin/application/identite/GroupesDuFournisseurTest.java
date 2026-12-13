package ca.vinaitsolution.telesoin.application.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.GroupesDuFournisseurEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.IncompatibilitesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.RolesEnMemoire;
import ca.vinaitsolution.telesoin.application.identite.DeciderDesRolesProposes.VueProposition;
import ca.vinaitsolution.telesoin.application.identite.GererLesCorrespondancesDeGroupes.Declaration;
import ca.vinaitsolution.telesoin.application.identite.GererLesCorrespondancesDeGroupes.VueCorrespondance;
import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DecisionSurProposition;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions.Paire;
import ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole;
import ca.vinaitsolution.telesoin.domain.identite.PermissionsIncompatibles;
import ca.vinaitsolution.telesoin.domain.identite.PropositionDeRole;
import ca.vinaitsolution.telesoin.domain.identite.RoleInvalide;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Groupes du fournisseur : proposer à la première connexion, l'administration décide (18.8, ADR-0249)")
class GroupesDuFournisseurTest {

    private static final IdentifiantEtablissement SQ_CN = new IdentifiantEtablissement("SQ-CN");
    private static final Instant MAINTENANT = Instant.parse("2026-12-13T14:00:00Z");
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private static final String PROPOSER = "conservation.epurations.proposer";
    private static final String APPROUVER = "conservation.epurations.approuver";
    private static final String ROLES = "identite.roles.administrer";
    private static final String GROUPE_SAD = "5f0c2b1e-1111-4a4a-9b9b-000000000001";
    private static final String GROUPE_CHEFS = "5f0c2b1e-1111-4a4a-9b9b-000000000002";

    private static final CatalogueDesPermissions CATALOGUE = CatalogueDesPermissions.depuis(CatalogueDesModules.constituer(
            List.of(DescripteurDeModule.declarer("conservation", "1", Set.of(), Set.of("conservation"), true)
                            .avecPermissions("epurations.proposer", "epurations.approuver"),
                    DescripteurDeModule.declarer("identite", "1", Set.of(), Set.of("identite"), true)
                            .avecPermissions("roles.administrer"))));

    private static final ContexteAutorisation ADMINISTRATION = new ContexteAutorisation("adm.roy", SQ_CN, Set.of(),
            EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
    private static final ContexteAutorisation INTERVENANTE = new ContexteAutorisation("inf.tremblay", SQ_CN, Set.of(),
            EnumSet.of(Role.ROLE_TS_INTERVENANT));

    private final RolesEnMemoire depotRoles = new RolesEnMemoire();
    private final IncompatibilitesEnMemoire incompatibilites = new IncompatibilitesEnMemoire();
    private final AtomicLong compteur = new AtomicLong();
    private final ChargementDesRoles chargement = new ChargementDesRoles(List.of(
            ModeleDeRole.de(Role.ROLE_TS_ADMINISTRATION, "Administration", true, ROLES),
            ModeleDeRole.de(Role.ROLE_TS_INTERVENANT, "Intervenant", true, PROPOSER)), depotRoles,
            () -> new UUID(9, compteur.incrementAndGet()), HORLOGE);
    private final DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes()
            .avec(compte("inf.tremblay"))
            .avec(compte("adm.roy"));
    private final GererLesRoles roles = new GererLesRoles(chargement, depotRoles, comptes, CATALOGUE, incompatibilites);
    private final GroupesDuFournisseurEnMemoire groupes = new GroupesDuFournisseurEnMemoire();
    private final GererLesCorrespondancesDeGroupes correspondances =
            new GererLesCorrespondancesDeGroupes(chargement, groupes);
    private final DeciderDesRolesProposes decider = new DeciderDesRolesProposes(chargement, groupes, roles);
    private final ProposerDesRolesParGroupes proposer =
            new ProposerDesRolesParGroupes(groupes, groupes, depotRoles, () -> new UUID(5, compteur.incrementAndGet()));

    private static CompteUtilisateur compte(String identifiant) {
        return CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, SQ_CN, identifiant,
                Set.of(Role.ROLE_TS_INTERVENANT), "empreinte", false), Instant.EPOCH);
    }

    private UUID creer(String code, String... permissions) {
        return UUID.fromString(roles.creer(ADMINISTRATION,
                new GererLesRoles.Composition(code, "Rôle " + code, Set.of(permissions))).id());
    }

    private UUID roleDeDepart() {
        return UUID.fromString(roles.lister(ADMINISTRATION).stream().filter(GererLesRoles.VueRole::deDepart)
                .findFirst().orElseThrow().id());
    }

    @Nested
    @DisplayName("correspondances déclarées par l'administration")
    class Correspondances {

        @Test
        @DisplayName("déclarée, lue avec le libellé du rôle, signée; retirée, elle ne propose plus rien")
        void declarerListerRetirer() {
            UUID sad = creer("SAD", PROPOSER);
            VueCorrespondance vue = correspondances.declarer(ADMINISTRATION,
                    new Declaration(GROUPE_SAD, "Infirmières SAD", sad));
            assertThat(vue.groupe()).isEqualTo(GROUPE_SAD);
            assertThat(vue.libelleDuRole()).isEqualTo("Rôle SAD");
            assertThat(vue.declareePar()).isEqualTo("adm.roy");
            assertThat(vue.declareeLe()).isEqualTo(MAINTENANT);
            assertThat(correspondances.lister(ADMINISTRATION)).containsExactly(vue);

            correspondances.retirer(ADMINISTRATION, UUID.fromString(vue.id()));
            assertThat(correspondances.lister(ADMINISTRATION)).isEmpty();
            assertThat(groupes.retrait(UUID.fromString(vue.id()))).isPresent();
            assertThatThrownBy(() -> correspondances.retirer(ADMINISTRATION, UUID.fromString(vue.id())))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("refuse un rôle de départ, un rôle absent ou inconnu, une correspondance en double")
        void refus() {
            UUID sad = creer("SAD", PROPOSER);
            correspondances.declarer(ADMINISTRATION, new Declaration(GROUPE_SAD, null, sad));
            assertThatThrownBy(() -> correspondances.declarer(ADMINISTRATION, new Declaration(GROUPE_SAD, null, sad)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("propose déjà");
            assertThatThrownBy(() -> correspondances.declarer(ADMINISTRATION,
                    new Declaration(GROUPE_SAD, null, roleDeDepart()))).isInstanceOf(RoleInvalide.class);
            assertThatThrownBy(() -> correspondances.declarer(ADMINISTRATION, new Declaration(GROUPE_SAD, null, null)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> correspondances.declarer(ADMINISTRATION, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> correspondances.declarer(ADMINISTRATION,
                    new Declaration(GROUPE_SAD, null, UUID.randomUUID()))).isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("réservé à qui administre les rôles")
        void autorisation() {
            assertThatThrownBy(() -> correspondances.lister(INTERVENANTE)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> decider.enAttente(INTERVENANTE)).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("proposition à la première connexion")
    class Propositions {

        @Test
        @DisplayName("les groupes du jeton proposent leurs rôles, sans rien attribuer")
        void proposer() {
            UUID sad = creer("SAD", PROPOSER);
            UUID chefs = creer("CHEFS", APPROUVER);
            correspondances.declarer(ADMINISTRATION, new Declaration(GROUPE_SAD, null, sad));
            correspondances.declarer(ADMINISTRATION, new Declaration(GROUPE_CHEFS, null, chefs));

            proposer.constater(SQ_CN, "inf.tremblay", List.of(GROUPE_SAD, "groupe-sans-correspondance"), MAINTENANT);

            List<VueProposition> enAttente = decider.enAttente(ADMINISTRATION);
            assertThat(enAttente).singleElement().satisfies(vue -> {
                assertThat(vue.compte()).isEqualTo("inf.tremblay");
                assertThat(vue.role()).isEqualTo(sad.toString());
                assertThat(vue.libelleDuRole()).isEqualTo("Rôle SAD");
                assertThat(vue.groupe()).isEqualTo(GROUPE_SAD);
                assertThat(vue.proposeeLe()).isEqualTo(MAINTENANT);
            });
            assertThat(depotRoles.rolesDe(SQ_CN, "inf.tremblay")).isEmpty();
        }

        @Test
        @DisplayName("sans groupe, rien; un rôle détenu ou déjà proposé ne l'est pas une seconde fois")
        void pasDeDoublon() {
            UUID sad = creer("SAD", PROPOSER);
            UUID chefs = creer("CHEFS", APPROUVER);
            correspondances.declarer(ADMINISTRATION, new Declaration(GROUPE_SAD, null, sad));
            correspondances.declarer(ADMINISTRATION, new Declaration(GROUPE_CHEFS, null, chefs));
            roles.attribuer(ADMINISTRATION, chefs, "inf.tremblay");

            proposer.constater(SQ_CN, "inf.tremblay", List.of(), MAINTENANT);
            assertThat(groupes.toutes()).isEmpty();
            proposer.constater(SQ_CN, "inf.tremblay", List.of(GROUPE_SAD, GROUPE_CHEFS), MAINTENANT);
            proposer.constater(SQ_CN, "inf.tremblay", List.of(GROUPE_SAD), MAINTENANT);
            proposer.constater(SQ_CN, "adm.roy", List.of(GROUPE_SAD), MAINTENANT);

            assertThat(groupes.toutes()).extracting(PropositionDeRole::compte, p -> p.role().valeur())
                    .containsExactly(org.assertj.core.groups.Tuple.tuple("inf.tremblay", sad),
                            org.assertj.core.groups.Tuple.tuple("adm.roy", sad));
        }
    }

    @Nested
    @DisplayName("décision de l'administration")
    class Decision {

        private UUID sad;

        private UUID proposee(String compte) {
            proposer.constater(SQ_CN, compte, List.of(GROUPE_SAD), MAINTENANT);
            return UUID.fromString(decider.enAttente(ADMINISTRATION).stream()
                    .filter(vue -> vue.compte().equals(compte)).findFirst().orElseThrow().id());
        }

        private void preparer(String... permissions) {
            sad = creer("SAD", permissions);
            correspondances.declarer(ADMINISTRATION, new Declaration(GROUPE_SAD, null, sad));
        }

        @Test
        @DisplayName("confirmer attribue le rôle et clôt la proposition, signée")
        void confirmer() {
            preparer(PROPOSER);
            UUID id = proposee("inf.tremblay");
            decider.confirmer(ADMINISTRATION, id);
            assertThat(depotRoles.rolesDe(SQ_CN, "inf.tremblay")).containsExactly(new IdentifiantRole(sad));
            assertThat(decider.enAttente(ADMINISTRATION)).isEmpty();
            PropositionDeRole decidee = groupes.parIdentifiant(SQ_CN, id).orElseThrow();
            assertThat(decidee.decisionPrise()).contains(DecisionSurProposition.CONFIRMEE);
            assertThat(decidee.decidee().par()).isEqualTo("adm.roy");
            assertThatThrownBy(() -> decider.confirmer(ADMINISTRATION, id)).isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("refuser n'attribue rien")
        void refuser() {
            preparer(PROPOSER);
            UUID id = proposee("inf.tremblay");
            decider.refuser(ADMINISTRATION, id);
            assertThat(depotRoles.rolesDe(SQ_CN, "inf.tremblay")).isEmpty();
            assertThat(groupes.parIdentifiant(SQ_CN, id).orElseThrow().decisionPrise())
                    .contains(DecisionSurProposition.REFUSEE);
            assertThatThrownBy(() -> decider.refuser(ADMINISTRATION, UUID.randomUUID()))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("les garde-fous de l'attribution valent : jamais à soi-même, jamais un cumul incompatible")
        void gardeFous() {
            preparer(APPROUVER);
            UUID pourSoi = proposee("adm.roy");
            assertThatThrownBy(() -> decider.confirmer(ADMINISTRATION, pourSoi)).isInstanceOf(RoleInvalide.class);
            assertThat(groupes.parIdentifiant(SQ_CN, pourSoi).orElseThrow().estEnAttente()).isTrue();

            // « inf.tremblay » propose déjà (rôle de départ); le rôle proposé approuve : la paire est interdite.
            new GererLaSeparationDesTaches(chargement, incompatibilites, CATALOGUE).declarer(ADMINISTRATION,
                    new Paire(PROPOSER, APPROUVER, "Qui propose n'approuve pas"));
            UUID incompatible = proposee("inf.tremblay");
            assertThatThrownBy(() -> decider.confirmer(ADMINISTRATION, incompatible))
                    .isInstanceOf(PermissionsIncompatibles.class);
            assertThat(groupes.parIdentifiant(SQ_CN, incompatible).orElseThrow().estEnAttente()).isTrue();
            assertThat(depotRoles.rolesDe(SQ_CN, "inf.tremblay")).isEmpty();
        }
    }
}
