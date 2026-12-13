package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.identite.CorrespondancesDeGroupes;
import ca.vinaitsolution.telesoin.domain.identite.DepotAttributionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.DepotCorrespondancesDeGroupes;
import ca.vinaitsolution.telesoin.domain.identite.DepotPropositionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.PropositionDeRole;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * À la première connexion institutionnelle, les groupes du jeton <strong>proposent</strong> des rôles, que
 * l'administration de l'établissement confirmera ou refusera (critère 18.8; ADR-0249).
 *
 * <p>Rien n'est attribué ici : l'attribution reste un geste signé de l'administration, sous la séparation des tâches
 * et l'interdiction de s'attribuer un rôle à soi-même. Un rôle déjà détenu, ou déjà proposé en attente, ne l'est pas
 * une seconde fois.
 */
public class ProposerDesRolesParGroupes implements PremiereConnexionInstitutionnelle {

    private final DepotCorrespondancesDeGroupes correspondances;
    private final DepotPropositionsDeRoles propositions;
    private final DepotAttributionsDeRoles attributions;
    private final Supplier<UUID> identifiants;

    public ProposerDesRolesParGroupes(DepotCorrespondancesDeGroupes correspondances,
                                      DepotPropositionsDeRoles propositions, DepotAttributionsDeRoles attributions,
                                      Supplier<UUID> identifiants) {
        this.correspondances = correspondances;
        this.propositions = propositions;
        this.attributions = attributions;
        this.identifiants = identifiants;
    }

    @Override
    public void constater(IdentifiantEtablissement etablissement, String compte, List<String> groupes,
                          Instant instant) {
        if (groupes.isEmpty()) {
            return;
        }
        Set<IdentifiantRole> exclus = new HashSet<>(attributions.rolesDe(etablissement, compte));
        propositions.enAttente(etablissement).stream()
                .filter(proposition -> proposition.compte().equals(compte))
                .forEach(proposition -> exclus.add(proposition.role()));
        Map<IdentifiantRole, String> proposes = new CorrespondancesDeGroupes(correspondances.enVigueur(etablissement))
                .proposes(groupes, exclus);
        proposes.forEach((role, groupe) -> propositions.enregistrer(PropositionDeRole.proposer(identifiants.get(),
                etablissement, compte, role, groupe, instant)));
    }
}
