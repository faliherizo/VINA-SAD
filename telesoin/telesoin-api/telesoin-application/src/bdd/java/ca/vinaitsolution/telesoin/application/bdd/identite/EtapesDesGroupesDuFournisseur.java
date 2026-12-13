package ca.vinaitsolution.telesoin.application.bdd.identite;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.GroupesDuFournisseurEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.IncompatibilitesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.RolesEnMemoire;
import ca.vinaitsolution.telesoin.application.identite.ChargementDesRoles;
import ca.vinaitsolution.telesoin.application.identite.DeciderDesRolesProposes;
import ca.vinaitsolution.telesoin.application.identite.GererLesCorrespondancesDeGroupes;
import ca.vinaitsolution.telesoin.application.identite.GererLesCorrespondancesDeGroupes.Declaration;
import ca.vinaitsolution.telesoin.application.identite.GererLesRoles;
import ca.vinaitsolution.telesoin.application.identite.ProposerDesRolesParGroupes;
import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole;
import ca.vinaitsolution.telesoin.domain.identite.RoleInvalide;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/** Étapes de « Les groupes du fournisseur d'identités proposent des rôles » (US-629, CE-01 à CE-06). */
public class EtapesDesGroupesDuFournisseur {

    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-12-13T14:00:00Z");
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private static final String PROPOSER = "conservation.epurations.proposer";
    private static final String ADMINISTRER = "identite.roles.administrer";
    private static final CatalogueDesPermissions CATALOGUE = CatalogueDesPermissions.depuis(
            CatalogueDesModules.constituer(List.of(
                    DescripteurDeModule.declarer("conservation", "1", Set.of(), Set.of("conservation"), true)
                            .avecPermissions("epurations.proposer"),
                    DescripteurDeModule.declarer("identite", "1", Set.of(), Set.of("identite"), true)
                            .avecPermissions("roles.administrer"))));
    private static final ContexteAutorisation ADMINISTRATION = new ContexteAutorisation("adm.roy", CAPITALE,
            Set.of(), EnumSet.of(Role.ROLE_TS_ADMINISTRATION));

    private final AtomicLong compteur = new AtomicLong();
    private final RolesEnMemoire roles = new RolesEnMemoire();
    private final ChargementDesRoles chargement = new ChargementDesRoles(List.of(
            ModeleDeRole.de(Role.ROLE_TS_ADMINISTRATION, "Administration", true, ADMINISTRER),
            ModeleDeRole.de(Role.ROLE_TS_INTERVENANT, "Intervenant", true, PROPOSER)), roles,
            () -> new UUID(9, compteur.incrementAndGet()), HORLOGE);
    private final GererLesRoles gererLesRoles = new GererLesRoles(chargement, roles, new DepotsEnMemoire.Comptes()
            .avec(compte("inf.tremblay")).avec(compte("adm.roy")), CATALOGUE, new IncompatibilitesEnMemoire());
    private final GroupesDuFournisseurEnMemoire groupes = new GroupesDuFournisseurEnMemoire();
    private final GererLesCorrespondancesDeGroupes correspondances =
            new GererLesCorrespondancesDeGroupes(chargement, groupes);
    private final DeciderDesRolesProposes decider = new DeciderDesRolesProposes(chargement, groupes, gererLesRoles);
    private final ProposerDesRolesParGroupes proposer = new ProposerDesRolesParGroupes(groupes, groupes, roles,
            () -> new UUID(5, compteur.incrementAndGet()));
    private final Map<String, String> identifiantsDesGroupes = new TreeMap<>();
    private final Map<String, UUID> identifiantsDesRoles = new TreeMap<>();
    private Throwable refus;

    private static CompteUtilisateur compte(String identifiant) {
        return CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, CAPITALE, identifiant,
                Set.of(Role.ROLE_TS_INTERVENANT), "empreinte", false), Instant.EPOCH);
    }

    /** Entra ID nomme ses groupes par un identifiant d'objet; le libellé n'est qu'un aide-mémoire. */
    private String groupe(String libelle) {
        return identifiantsDesGroupes.computeIfAbsent(libelle,
                ignore -> new UUID(7, identifiantsDesGroupes.size() + 1L).toString());
    }

    @Etantdonné("le groupe {string} mis en correspondance avec le rôle {string}")
    public void correspondance(String libelleDuGroupe, String role) {
        UUID cree = UUID.fromString(gererLesRoles.creer(ADMINISTRATION,
                new GererLesRoles.Composition(role, role, Set.of(PROPOSER))).id());
        identifiantsDesRoles.put(role, cree);
        correspondances.declarer(ADMINISTRATION, new Declaration(groupe(libelleDuGroupe), libelleDuGroupe, cree));
    }

    @Quand("{string} se connecte pour la première fois, membre de {string} et de {string}")
    public void premiereConnexion(String compte, String premier, String second) {
        proposer.constater(CAPITALE, compte, List.of(groupe(premier), groupe(second)), MAINTENANT);
    }

    @Quand("l'administration confirme la proposition de {string}")
    public void confirmer(String compte) {
        decider(compte, true);
    }

    @Quand("l'administration refuse la proposition de {string}")
    public void refuser(String compte) {
        decider(compte, false);
    }

    private void decider(String compte, boolean confirmee) {
        UUID id = UUID.fromString(decider.enAttente(ADMINISTRATION).stream()
                .filter(vue -> vue.compte().equals(compte)).findFirst().orElseThrow().id());
        try {
            if (confirmee) {
                decider.confirmer(ADMINISTRATION, id);
            } else {
                decider.refuser(ADMINISTRATION, id);
            }
        } catch (RuntimeException refusee) {
            refus = refusee;
        }
    }

    @Quand("l'administration fait correspondre le groupe {string} au rôle de départ")
    public void roleDeDepart(String libelleDuGroupe) {
        UUID depart = UUID.fromString(gererLesRoles.lister(ADMINISTRATION).stream()
                .filter(GererLesRoles.VueRole::deDepart).findFirst().orElseThrow().id());
        try {
            correspondances.declarer(ADMINISTRATION, new Declaration(groupe(libelleDuGroupe), null, depart));
        } catch (RuntimeException refusee) {
            refus = refusee;
        }
    }

    @Alors("une seule proposition attend : {string} pour {string}")
    public void uneProposition(String role, String compte) {
        assertThat(decider.enAttente(ADMINISTRATION)).singleElement().satisfies(vue -> {
            assertThat(vue.compte()).isEqualTo(compte);
            assertThat(vue.libelleDuRole()).isEqualTo(role);
            assertThat(vue.groupe()).isEqualTo(groupe("Infirmières SAD"));
        });
    }

    @Alors("aucune proposition n'attend")
    public void aucuneProposition() {
        assertThat(decider.enAttente(ADMINISTRATION)).isEmpty();
    }

    @Alors("{string} ne détient aucun rôle personnalisé")
    public void aucunRole(String compte) {
        assertThat(roles.rolesDe(CAPITALE, compte)).isEmpty();
    }

    @Alors("{string} détient le rôle {string}")
    public void detient(String compte, String role) {
        assertThat(roles.rolesDe(CAPITALE, compte)).containsExactly(new IdentifiantRole(identifiantsDesRoles.get(role)));
    }

    @Alors("la décision est refusée comme rôle invalide")
    public void roleInvalide() {
        assertThat(refus).isInstanceOf(RoleInvalide.class);
    }
}
