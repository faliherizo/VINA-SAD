package ca.vinaitsolution.telesoin.application.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.IncompatibilitesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.RolesEnMemoire;
import ca.vinaitsolution.telesoin.application.identite.GererLaSeparationDesTaches.VueIncompatibilite;
import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions.Paire;
import ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole;
import ca.vinaitsolution.telesoin.domain.identite.PermissionsIncompatibles;
import ca.vinaitsolution.telesoin.domain.identite.RoleInvalide;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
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
import org.junit.jupiter.api.Test;

@DisplayName("Séparation des tâches et matrice des rôles (critère 18.8, ADR-0082)")
class SeparationDesTachesApplicationTest {

    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final String PROPOSER = "conservation.epurations.proposer";
    private static final String APPROUVER = "conservation.epurations.approuver";
    private static final String CALENDRIER = "conservation.calendrier.consulter";
    private static final String ROLES = "identite.roles.administrer";
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2026-11-24T15:00:00Z"), ZoneOffset.UTC);

    private static final CatalogueDesPermissions CATALOGUE = CatalogueDesPermissions.depuis(CatalogueDesModules.constituer(
            List.of(DescripteurDeModule.declarer("conservation", "1", Set.of(), Set.of("conservation"), true)
                            .avecPermissions("epurations.proposer", "epurations.approuver", "calendrier.consulter"),
                    DescripteurDeModule.declarer("identite", "1", Set.of(), Set.of("identite"), true)
                            .avecPermissions("roles.administrer"))));

    private static final List<ModeleDeRole> MODELES = List.of(
            ModeleDeRole.de(Role.ROLE_TS_ADMINISTRATION, "Administration", true, ROLES, CALENDRIER),
            ModeleDeRole.de(Role.ROLE_TS_INTERVENANT, "Intervenant", true, PROPOSER),
            ModeleDeRole.de(Role.ROLE_TS_PARC, "Parc", true));

    private static final ContexteAutorisation ADMINISTRATION = new ContexteAutorisation("admin.gim", GIM, Set.of(),
            EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
    private static final ContexteAutorisation INTERVENANTE = new ContexteAutorisation("inf.liaison", GIM, Set.of(),
            EnumSet.of(Role.ROLE_TS_INTERVENANT));
    private static final Paire PROPOSER_OU_APPROUVER = new Paire(PROPOSER, APPROUVER, "Qui propose n'approuve pas");

    private final RolesEnMemoire depotRoles = new RolesEnMemoire();
    private final IncompatibilitesEnMemoire incompatibilites = new IncompatibilitesEnMemoire();
    private final AtomicLong compteur = new AtomicLong();
    private final ChargementDesRoles chargement =
            new ChargementDesRoles(MODELES, depotRoles, () -> new UUID(7, compteur.incrementAndGet()), HORLOGE);
    private final DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes()
            .avec(compte("inf.liaison", Role.ROLE_TS_INTERVENANT))
            .avec(compte("tech.parc", Role.ROLE_TS_PARC));
    private final GererLesRoles roles = new GererLesRoles(chargement, depotRoles, comptes, CATALOGUE, incompatibilites);
    private final GererLaSeparationDesTaches separation =
            new GererLaSeparationDesTaches(chargement, incompatibilites, CATALOGUE);
    private final ExporterLaMatriceDesRoles matrice =
            new ExporterLaMatriceDesRoles(chargement, incompatibilites, CATALOGUE);

    private static CompteUtilisateur compte(String identifiant, Role role) {
        return CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, GIM, identifiant,
                Set.of(role), "empreinte", false), Instant.EPOCH);
    }

    private UUID creer(String code, String... permissions) {
        return UUID.fromString(roles.creer(ADMINISTRATION,
                new GererLesRoles.Composition(code, "Rôle " + code, Set.of(permissions))).id());
    }

    private VueIncompatibilite declarerProposerOuApprouver() {
        return separation.declarer(ADMINISTRATION, PROPOSER_OU_APPROUVER);
    }

    @Test
    @DisplayName("aucune règle n'est semée; une règle déclarée se lit, rangée et signée")
    void declarerEtLister() {
        assertThat(separation.lister(ADMINISTRATION)).isEmpty();

        VueIncompatibilite declaree = declarerProposerOuApprouver();

        assertThat(declaree.premiere()).isEqualTo(APPROUVER);
        assertThat(declaree.seconde()).isEqualTo(PROPOSER);
        assertThat(declaree.motif()).isEqualTo("Qui propose n'approuve pas");
        assertThat(declaree.declareePar()).isEqualTo("admin.gim");
        assertThat(declaree.declareeLe()).isEqualTo(HORLOGE.instant());
        assertThat(separation.lister(ADMINISTRATION)).containsExactly(declaree);
    }

    @Test
    @DisplayName("un rôle composé qui réunit la paire est refusé, et rien n'est enregistré")
    void compositionRefusee() {
        declarerProposerOuApprouver();
        int ecritures = depotRoles.ecritures();

        assertThatThrownBy(() -> creer("TOUT", PROPOSER, APPROUVER)).isInstanceOf(PermissionsIncompatibles.class)
                .hasMessageContaining("« " + APPROUVER + " » et « " + PROPOSER + " »")
                .hasMessageContaining("le rôle « Rôle TOUT »");
        assertThat(depotRoles.ecritures()).isEqualTo(ecritures);
        UUID approuve = creer("APPROUVE", APPROUVER);
        assertThatThrownBy(() -> roles.modifier(ADMINISTRATION, approuve,
                new GererLesRoles.Composition(null, "Approuve", Set.of(APPROUVER, PROPOSER))))
                .isInstanceOf(PermissionsIncompatibles.class).hasMessageContaining("le rôle « Approuve »");
    }

    @Test
    @DisplayName("une attribution qui ferait réunir la paire au cumul des rôles est refusée; ailleurs, elle passe")
    void attributionRefusee() {
        declarerProposerOuApprouver();
        UUID approuve = creer("APPROUVE", APPROUVER);

        assertThatThrownBy(() -> roles.attribuer(ADMINISTRATION, approuve, "inf.liaison"))
                .as("son rôle de départ d'intervenante propose déjà")
                .isInstanceOf(PermissionsIncompatibles.class).hasMessageContaining("le compte « inf.liaison »");
        assertThat(depotRoles.mouvements(GIM, new IdentifiantRole(approuve))).isEmpty();

        assertThat(roles.attribuer(ADMINISTRATION, approuve, "tech.parc").comptes()).containsExactly("tech.parc");
        UUID propose = creer("PROPOSE", PROPOSER);
        assertThatThrownBy(() -> roles.attribuer(ADMINISTRATION, propose, "tech.parc"))
                .as("le cumul de deux rôles personnalisés").isInstanceOf(PermissionsIncompatibles.class);
        roles.desactiver(ADMINISTRATION, approuve);
        assertThatThrownBy(() -> roles.attribuer(ADMINISTRATION, propose, "tech.parc"))
                .as("un rôle désactivé compte : une réactivation le rendrait").isInstanceOf(PermissionsIncompatibles.class);
    }

    @Test
    @DisplayName("recomposer un rôle attribué ne peut réunir la paire chez l'un de ses titulaires")
    void recompositionDUnRoleAttribue() {
        declarerProposerOuApprouver();
        UUID calendrier = creer("CALENDRIER", CALENDRIER);
        roles.attribuer(ADMINISTRATION, calendrier, "tech.parc");
        roles.attribuer(ADMINISTRATION, calendrier, "inf.liaison");
        depotRoles.attribuer(GIM, "compte.disparu", new IdentifiantRole(calendrier),
                new SignatureDeVersion("admin.gim", HORLOGE.instant()));

        assertThatThrownBy(() -> roles.modifier(ADMINISTRATION, calendrier,
                new GererLesRoles.Composition(null, "Calendrier", Set.of(CALENDRIER, APPROUVER))))
                .isInstanceOf(PermissionsIncompatibles.class).hasMessageContaining("le compte « inf.liaison »");
        roles.retirer(ADMINISTRATION, calendrier, "inf.liaison");
        assertThat(roles.modifier(ADMINISTRATION, calendrier,
                new GererLesRoles.Composition(null, "Calendrier", Set.of(CALENDRIER, APPROUVER))).permissions())
                .as("un compte disparu n'a plus de rôle de départ").containsExactly(CALENDRIER, APPROUVER);
    }

    @Test
    @DisplayName("refuse une paire déjà séparée, une paire qu'un rôle réunit, une permission inconnue, sans permission")
    void declarationsRefusees() {
        declarerProposerOuApprouver();

        assertThatThrownBy(() -> separation.declarer(ADMINISTRATION, new Paire(APPROUVER, PROPOSER, "Encore")))
                .isInstanceOf(RoleInvalide.class).hasMessageContaining("déjà déclarées incompatibles");
        assertThatThrownBy(() -> separation.declarer(ADMINISTRATION, new Paire(ROLES, CALENDRIER, "m")))
                .as("le rôle de départ d'administration les réunit").hasMessageContaining("« Administration »");
        assertThatThrownBy(() -> separation.declarer(ADMINISTRATION, new Paire(ROLES, "inconnue.x.y", "m")))
                .isInstanceOf(RoleInvalide.class).hasMessageContaining("inconnue.x.y");
        assertThatThrownBy(() -> separation.declarer(INTERVENANTE, PROPOSER_OU_APPROUVER)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> separation.lister(INTERVENANTE)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> separation.lever(INTERVENANTE, UUID.randomUUID())).isInstanceOf(AccesRefuse.class);
        assertThat(separation.lister(ADMINISTRATION)).hasSize(1);
    }

    @Test
    @DisplayName("une règle levée cesse de s'appliquer, et sa levée reste inscrite et signée")
    void lever() {
        UUID id = UUID.fromString(declarerProposerOuApprouver().id());

        separation.lever(ADMINISTRATION, id);

        assertThat(separation.lister(ADMINISTRATION)).isEmpty();
        assertThat(incompatibilites.levee(id).par()).isEqualTo("admin.gim");
        assertThat(creer("TOUT", PROPOSER, APPROUVER)).isNotNull();
        assertThatThrownBy(() -> separation.lever(ADMINISTRATION, id)).isInstanceOf(RessourceIntrouvable.class);
        ContexteAutorisation ailleurs = new ContexteAutorisation("admin.bsl", new IdentifiantEtablissement("SQ-BSL"),
                Set.of(), EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
        UUID ici = UUID.fromString(separation.declarer(ADMINISTRATION, new Paire(CALENDRIER, PROPOSER, "m")).id());
        assertThatThrownBy(() -> separation.lever(ailleurs, ici)).isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("à la création d'un compte, ses rôles codés ne réunissent aucune paire; sans règle, rien n'est semé")
    void rolesCodesALaCreation() {
        CumulDesRolesDeDepart cumul = new CumulDesRolesDeDepart(chargement, incompatibilites);
        cumul.exigerCompatible(GIM, "nouveau", EnumSet.of(Role.ROLE_TS_ADMINISTRATION, Role.ROLE_TS_INTERVENANT));
        assertThat(depotRoles.ecritures()).as("sans règle, les rôles ne sont pas semés").isZero();

        separation.declarer(ADMINISTRATION, new Paire(CALENDRIER, PROPOSER, "Qui tient le calendrier ne propose pas"));

        cumul.exigerCompatible(GIM, "nouveau", EnumSet.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PARC));
        assertThatThrownBy(() -> cumul.exigerCompatible(GIM, "nouveau",
                EnumSet.of(Role.ROLE_TS_ADMINISTRATION, Role.ROLE_TS_INTERVENANT)))
                .isInstanceOf(PermissionsIncompatibles.class).hasMessageContaining("le compte « nouveau »");
    }

    @Test
    @DisplayName("la matrice : une ligne par permission composable, une colonne par rôle, les incompatibilités")
    void matrice() {
        declarerProposerOuApprouver();
        creer("APPROUVE", APPROUVER);

        ExporterLaMatriceDesRoles.VueMatrice vue = matrice.exporter(ADMINISTRATION);

        assertThat(vue.entete()).containsExactly("Module", "Permission",
                "ADMINISTRATION — Administration (de départ)", "INTERVENANT — Intervenant (de départ)",
                "PARC — Parc (de départ)", "APPROUVE — Rôle APPROUVE (personnalisé)", "Incompatible avec");
        assertThat(vue.lignes()).containsExactly(
                List.of("conservation", CALENDRIER, "X", "", "", "", ""),
                List.of("conservation", APPROUVER, "", "", "", "X", PROPOSER),
                List.of("conservation", PROPOSER, "", "X", "", "", APPROUVER),
                List.of("identite", ROLES, "X", "", "", "", ""));
        assertThatThrownBy(() -> matrice.exporter(INTERVENANTE)).isInstanceOf(AccesRefuse.class);
    }
}
