package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotAttributionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotIncompatibilitesDePermissions;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.MouvementDAttribution;
import ca.vinaitsolution.telesoin.domain.identite.PorteeDuRole;
import ca.vinaitsolution.telesoin.domain.identite.RoleDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.RoleInvalide;
import ca.vinaitsolution.telesoin.domain.identite.RolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.SeparationDesTaches;
import ca.vinaitsolution.telesoin.domain.identite.VersionDeRole;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * US-204 (DYN-04) — l'administration de l'établissement compose des rôles de permissions et les
 * attribue aux comptes.
 *
 * <p>Deux garde-fous (ADR-0007) : on ne s'attribue jamais un rôle à soi-même — sinon administrer
 * les rôles suffirait pour s'ouvrir n'importe quel dossier —, et toute composition ou attribution
 * est journalisée.
 *
 * <p>FONC-T05 : chaque changement d'un rôle en publie une version signée, et chaque attribution ou
 * retrait est inscrit au registre des mouvements — l'historique se relit, jamais ne se réécrit.
 *
 * <p>Critère 18.8 (ADR-0082) : aucun rôle composé, et aucun cumul de rôles attribué à une personne, ne
 * réunit deux permissions que l'établissement a déclarées incompatibles.
 */
public class GererLesRoles {

    private final ChargementDesRoles roles;
    private final DepotAttributionsDeRoles attributions;
    private final DepotComptes comptes;
    private final CatalogueDesPermissions catalogue;
    private final DepotIncompatibilitesDePermissions incompatibilites;

    public GererLesRoles(ChargementDesRoles roles, DepotAttributionsDeRoles attributions, DepotComptes comptes,
                         CatalogueDesPermissions catalogue, DepotIncompatibilitesDePermissions incompatibilites) {
        this.roles = roles;
        this.attributions = attributions;
        this.comptes = comptes;
        this.catalogue = catalogue;
        this.incompatibilites = incompatibilites;
    }

    /**
     * Un rôle, ses permissions, sa portée et — s'il est personnalisé — les comptes qui le détiennent.
     */
    public record VueRole(String id, String code, String libelle, List<String> permissions, boolean actif,
                          boolean deDepart, List<String> comptes, String portee) {
    }

    /** Ce qu'un rôle personnalisé, et celui-là seulement, peut contenir. */
    public record Composition(String code, String libelle, Set<String> permissions) {
    }

    /** Une version publiée d'un rôle, telle que l'historique la montre. */
    public record VueVersion(int numero, String libelle, List<String> permissions, boolean actif, String portee,
                             String signePar, Instant signeLe) {
    }

    /** Une attribution ({@code attribution} vrai) ou un retrait du rôle à un compte. */
    public record VueMouvement(String compte, boolean attribution, String signePar, Instant signeLe) {
    }

    /** L'historique d'un rôle : ses versions et ses mouvements, du plus récent au plus ancien. */
    public record VueHistorique(String role, String code, List<VueVersion> versions, List<VueMouvement> mouvements) {
    }

    public List<VueRole> lister(ContexteAutorisation contexte) {
        exigerAdministration(contexte);
        return roles.charger(contexte.etablissement()).roles().stream()
                .map(role -> versVue(contexte, role))
                .toList();
    }

    public List<String> permissionsComposables(ContexteAutorisation contexte) {
        exigerAdministration(contexte);
        return List.copyOf(catalogue.composables());
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_ROLE)
    public VueRole creer(ContexteAutorisation contexte, Composition composition) {
        exigerAdministration(contexte);
        IdentifiantRole id = new IdentifiantRole(roles.nouvelIdentifiant());
        RolesDEtablissement crees = roles.charger(contexte.etablissement()).creer(id, composition.code(),
                composition.libelle(), composition.permissions(), catalogue);
        separation(contexte).exigerRoleCompatible(crees.role(id));
        roles.enregistrer(crees, roles.signature(contexte));
        return versVue(contexte, crees.role(id));
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_ROLE)
    public VueRole modifier(ContexteAutorisation contexte, UUID id, Composition composition) {
        return appliquer(contexte, id, tous -> {
            RolesDEtablissement modifies = tous.modifier(new IdentifiantRole(id), composition.libelle(),
                    composition.permissions(), catalogue);
            exigerCompatibles(contexte, modifies, modifies.role(new IdentifiantRole(id)));
            return modifies;
        });
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_ROLE)
    public VueRole desactiver(ContexteAutorisation contexte, UUID id) {
        return appliquer(contexte, id, tous -> tous.desactiver(new IdentifiantRole(id)));
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_ROLE)
    public VueRole reactiver(ContexteAutorisation contexte, UUID id) {
        return appliquer(contexte, id, tous -> tous.reactiver(new IdentifiantRole(id)));
    }

    /** FONC-T01 : restreint un rôle personnalisé à l'équipe, ou le rend à tout l'établissement. */
    @Journalise(ActeJournalise.ADMINISTRER_UN_ROLE)
    public VueRole porter(ContexteAutorisation contexte, UUID id, PorteeDuRole portee) {
        return appliquer(contexte, id, tous -> tous.porter(new IdentifiantRole(id), portee));
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_ROLE)
    public VueRole attribuer(ContexteAutorisation contexte, UUID id, String compte) {
        RoleDEtablissement role = personnalise(contexte, id, compte);
        Set<IdentifiantRole> apres = new HashSet<>(attributions.rolesDe(contexte.etablissement(), compte));
        apres.add(role.id());
        exigerCumulCompatible(separation(contexte), roles.charger(contexte.etablissement()), compte, apres);
        attributions.attribuer(contexte.etablissement(), compte, role.id(), roles.signature(contexte));
        return versVue(contexte, role);
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_ROLE)
    public VueRole retirer(ContexteAutorisation contexte, UUID id, String compte) {
        RoleDEtablissement role = personnalise(contexte, id, compte);
        attributions.retirer(contexte.etablissement(), compte, role.id(), roles.signature(contexte));
        return versVue(contexte, role);
    }

    /** FONC-T05 : les versions publiées d'un rôle, de départ ou personnalisé, et ses mouvements. */
    public VueHistorique historique(ContexteAutorisation contexte, UUID id) {
        exigerAdministration(contexte);
        RoleDEtablissement role = roles.charger(contexte.etablissement()).role(new IdentifiantRole(id));
        List<VueVersion> versions = roles.versions(contexte.etablissement(), role.id()).stream()
                .map(GererLesRoles::vue).toList().reversed();
        List<VueMouvement> mouvements = attributions.mouvements(contexte.etablissement(), role.id()).stream()
                .map(GererLesRoles::vue).toList().reversed();
        return new VueHistorique(role.id().valeur().toString(), role.code(), versions, mouvements);
    }

    private static VueVersion vue(VersionDeRole version) {
        return new VueVersion(version.numero(), version.libelle(), List.copyOf(version.permissions()), version.actif(),
                version.portee().name(), version.signature().par(), version.signature().le());
    }

    private static VueMouvement vue(MouvementDAttribution mouvement) {
        return new VueMouvement(mouvement.compte(), mouvement.attribution(), mouvement.signature().par(),
                mouvement.signature().le());
    }

    private RoleDEtablissement personnalise(ContexteAutorisation contexte, UUID id, String compte) {
        exigerAdministration(contexte);
        if (compte.equals(contexte.identifiantUtilisateur())) {
            throw new RoleInvalide("refus.application.identite.attribue-retire-role-soi-demandez-autre-personne",
                    "On ne s'attribue ni ne se retire un rôle à soi-même : demandez-le à une autre personne de "
                    + "l'administration.");
        }
        comptes.parIdentifiantDeConnexion(compte)
                .map(CompteUtilisateur::etablissement)
                .filter(contexte.etablissement()::equals)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.identite.aucun-compte-etablissement",
                        "Aucun compte « {{compte}} » dans cet établissement.",
                        ParametreDeRefus.texte("compte", String.valueOf(compte))));
        RoleDEtablissement role = roles.charger(contexte.etablissement()).role(new IdentifiantRole(id));
        if (role.estDeDepart()) {
            throw new RoleInvalide("refus.application.identite.role-depart-attribue-compte-ecran-comptes",
                    "Un rôle de départ s'attribue avec le compte, à l'écran des comptes.");
        }
        return role;
    }

    /**
     * Le rôle modifié, et le cumul de chacun de ses titulaires : retoucher un rôle déjà attribué ne doit pas
     * réunir, chez une personne, ce qu'aucune attribution n'aurait laissé passer.
     */
    private void exigerCompatibles(ContexteAutorisation contexte, RolesDEtablissement tous, RoleDEtablissement role) {
        SeparationDesTaches separation = separation(contexte);
        separation.exigerRoleCompatible(role);
        for (String titulaire : attributions.comptesAyant(contexte.etablissement(), role.id())) {
            exigerCumulCompatible(separation, tous, titulaire, attributions.rolesDe(contexte.etablissement(), titulaire));
        }
    }

    private void exigerCumulCompatible(SeparationDesTaches separation, RolesDEtablissement tous, String compte,
                                       Set<IdentifiantRole> attribues) {
        Set<Role> codes = comptes.parIdentifiantDeConnexion(compte).map(CompteUtilisateur::roles).orElse(Set.of());
        separation.exigerCumulCompatible(compte, tous.permissionsCumulees(codes, attribues));
    }

    private SeparationDesTaches separation(ContexteAutorisation contexte) {
        return SeparationDesTaches.de(incompatibilites.enVigueur(contexte.etablissement()));
    }

    private VueRole appliquer(ContexteAutorisation contexte, UUID id, UnaryOperator<RolesDEtablissement> operation) {
        exigerAdministration(contexte);
        RolesDEtablissement modifies = operation.apply(roles.charger(contexte.etablissement()));
        roles.enregistrer(modifies, roles.signature(contexte));
        return versVue(contexte, modifies.role(new IdentifiantRole(id)));
    }

    private VueRole versVue(ContexteAutorisation contexte, RoleDEtablissement role) {
        List<String> titulaires = role.estDeDepart() ? List.of()
                : attributions.comptesAyant(contexte.etablissement(), role.id()).stream().sorted().toList();
        return new VueRole(role.id().valeur().toString(), role.code(), role.libelle(), List.copyOf(role.permissions()),
                role.actif(), role.estDeDepart(), titulaires, role.portee().name());
    }

    private static void exigerAdministration(ContexteAutorisation contexte) {
        contexte.exigerPermission("identite.roles.administrer", Role.ROLE_TS_ADMINISTRATION);
    }
}
