package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.identite.CorrespondanceDeGroupe;
import ca.vinaitsolution.telesoin.domain.identite.CorrespondancesDeGroupes;
import ca.vinaitsolution.telesoin.domain.identite.DepotCorrespondancesDeGroupes;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.RoleDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.RoleInvalide;
import ca.vinaitsolution.telesoin.domain.identite.RolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Critère 18.8 (ADR-0249) — l'administration de l'établissement déclare quels groupes de son fournisseur d'identités
 * proposent quels rôles personnalisés, à la première connexion de leurs membres.
 *
 * <p>Seuls les rôles personnalisés : un rôle de départ s'attribue avec le compte. La même permission que pour
 * composer et attribuer les rôles.
 */
public class GererLesCorrespondancesDeGroupes {

    private final ChargementDesRoles roles;
    private final DepotCorrespondancesDeGroupes depot;

    public GererLesCorrespondancesDeGroupes(ChargementDesRoles roles, DepotCorrespondancesDeGroupes depot) {
        this.roles = roles;
        this.depot = depot;
    }

    /** Ce que l'administration saisit. */
    public record Declaration(String groupe, String libelleDuGroupe, UUID role) {
    }

    /** Une correspondance en vigueur, telle que l'écran la montre. */
    public record VueCorrespondance(String id, String groupe, String libelleDuGroupe, String role,
                                    String libelleDuRole, String declareePar, Instant declareeLe) {
    }

    public List<VueCorrespondance> lister(ContexteAutorisation contexte) {
        exigerAdministration(contexte);
        RolesDEtablissement tous = roles.charger(contexte.etablissement());
        return depot.enVigueur(contexte.etablissement()).stream().map(correspondance -> vue(correspondance, tous))
                .toList();
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_ROLE)
    public VueCorrespondance declarer(ContexteAutorisation contexte, Declaration declaration) {
        exigerAdministration(contexte);
        if (declaration == null || declaration.role() == null) {
            throw new RegleMetierViolee("refus.application.identite.correspondance-nomme-role",
                    "Une correspondance nomme le rôle que le groupe propose.");
        }
        RolesDEtablissement tous = roles.charger(contexte.etablissement());
        RoleDEtablissement role = tous.role(new IdentifiantRole(declaration.role()));
        if (role.estDeDepart()) {
            throw new RoleInvalide("refus.application.identite.groupe-propose-role-personnalise",
                    "Un groupe ne propose qu'un rôle personnalisé : un rôle de départ s'attribue avec le compte.");
        }
        CorrespondanceDeGroupe correspondance = new CorrespondanceDeGroupe(roles.nouvelIdentifiant(),
                contexte.etablissement(), declaration.groupe(), declaration.libelleDuGroupe(), role.id(),
                roles.signature(contexte));
        if (new CorrespondancesDeGroupes(depot.enVigueur(contexte.etablissement()))
                .relieDeja(correspondance.groupe(), role.id())) {
            throw new RegleMetierViolee("refus.application.identite.correspondance-deja-declaree",
                    "Ce groupe propose déjà ce rôle.");
        }
        depot.declarer(correspondance);
        return vue(correspondance, tous);
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_ROLE)
    public void retirer(ContexteAutorisation contexte, UUID id) {
        exigerAdministration(contexte);
        boolean enVigueur = depot.enVigueur(contexte.etablissement()).stream()
                .anyMatch(correspondance -> correspondance.identifiant().equals(id));
        if (!enVigueur) {
            throw new RessourceIntrouvable("refus.application.identite.aucune-correspondance-en-vigueur",
                    "Aucune correspondance en vigueur sous cet identifiant.");
        }
        depot.retirer(contexte.etablissement(), id, roles.signature(contexte));
    }

    private static VueCorrespondance vue(CorrespondanceDeGroupe correspondance, RolesDEtablissement tous) {
        return new VueCorrespondance(correspondance.identifiant().toString(), correspondance.groupe(),
                correspondance.libelleDuGroupe(), correspondance.role().valeur().toString(),
                tous.role(correspondance.role()).libelle(), correspondance.declaration().par(),
                correspondance.declaration().le());
    }

    static void exigerAdministration(ContexteAutorisation contexte) {
        contexte.exigerPermission("identite.roles.administrer", Role.ROLE_TS_ADMINISTRATION);
    }
}
