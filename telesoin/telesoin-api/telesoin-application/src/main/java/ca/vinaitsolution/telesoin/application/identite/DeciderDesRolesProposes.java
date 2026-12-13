package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.identite.DecisionSurProposition;
import ca.vinaitsolution.telesoin.domain.identite.DepotPropositionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.PropositionDeRole;
import ca.vinaitsolution.telesoin.domain.identite.RolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Critère 18.8 (ADR-0249) — l'administration de l'établissement confirme ou refuse les rôles que les groupes du
 * fournisseur ont proposés à la première connexion.
 *
 * <p>Confirmer, c'est attribuer : par {@link GererLesRoles#attribuer}, donc sous les mêmes garde-fous — jamais à soi-même,
 * jamais un cumul de permissions incompatibles. Si l'attribution est refusée, la proposition reste en attente.
 */
public class DeciderDesRolesProposes {

    private final ChargementDesRoles roles;
    private final DepotPropositionsDeRoles propositions;
    private final GererLesRoles gererLesRoles;

    public DeciderDesRolesProposes(ChargementDesRoles roles, DepotPropositionsDeRoles propositions,
                                   GererLesRoles gererLesRoles) {
        this.roles = roles;
        this.propositions = propositions;
        this.gererLesRoles = gererLesRoles;
    }

    /** Une proposition en attente, telle que l'écran la montre. */
    public record VueProposition(String id, String compte, String role, String libelleDuRole, String groupe,
                                 Instant proposeeLe) {
    }

    public List<VueProposition> enAttente(ContexteAutorisation contexte) {
        GererLesCorrespondancesDeGroupes.exigerAdministration(contexte);
        RolesDEtablissement tous = roles.charger(contexte.etablissement());
        return propositions.enAttente(contexte.etablissement()).stream()
                .map(proposition -> new VueProposition(proposition.identifiant().toString(), proposition.compte(),
                        proposition.role().valeur().toString(), tous.role(proposition.role()).libelle(),
                        proposition.groupe(), proposition.proposeeLe()))
                .toList();
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_ROLE)
    public void confirmer(ContexteAutorisation contexte, UUID id) {
        PropositionDeRole proposition = enAttente(contexte, id);
        gererLesRoles.attribuer(contexte, proposition.role().valeur(), proposition.compte());
        propositions.enregistrer(proposition.decider(DecisionSurProposition.CONFIRMEE, roles.signature(contexte)));
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_ROLE)
    public void refuser(ContexteAutorisation contexte, UUID id) {
        PropositionDeRole proposition = enAttente(contexte, id);
        propositions.enregistrer(proposition.decider(DecisionSurProposition.REFUSEE, roles.signature(contexte)));
    }

    private PropositionDeRole enAttente(ContexteAutorisation contexte, UUID id) {
        GererLesCorrespondancesDeGroupes.exigerAdministration(contexte);
        return propositions.parIdentifiant(contexte.etablissement(), id).filter(PropositionDeRole::estEnAttente)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.identite.aucune-proposition-en-attente",
                        "Aucune proposition de rôle en attente sous cet identifiant."));
    }
}
