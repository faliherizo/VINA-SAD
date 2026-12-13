package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.identite.CorrespondanceDeGroupe;
import ca.vinaitsolution.telesoin.domain.identite.DepotCorrespondancesDeGroupes;
import ca.vinaitsolution.telesoin.domain.identite.DepotPropositionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.PropositionDeRole;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Correspondances de groupes et propositions de rôles en mémoire, pour les essais (ADR-0249). */
public class GroupesDuFournisseurEnMemoire implements DepotCorrespondancesDeGroupes, DepotPropositionsDeRoles {

    private final List<CorrespondanceDeGroupe> correspondances = new ArrayList<>();
    private final Map<UUID, SignatureDeVersion> retraits = new LinkedHashMap<>();
    private final Map<UUID, PropositionDeRole> propositions = new LinkedHashMap<>();

    @Override
    public List<CorrespondanceDeGroupe> enVigueur(IdentifiantEtablissement etablissement) {
        return correspondances.stream().filter(c -> c.etablissement().equals(etablissement))
                .filter(c -> !retraits.containsKey(c.identifiant())).toList();
    }

    @Override
    public void declarer(CorrespondanceDeGroupe correspondance) {
        correspondances.add(correspondance);
    }

    @Override
    public void retirer(IdentifiantEtablissement etablissement, UUID identifiant, SignatureDeVersion retrait) {
        boolean ici = correspondances.stream()
                .anyMatch(c -> c.identifiant().equals(identifiant) && c.etablissement().equals(etablissement));
        if (ici) {
            retraits.putIfAbsent(identifiant, retrait);
        }
    }

    public Optional<SignatureDeVersion> retrait(UUID identifiant) {
        return Optional.ofNullable(retraits.get(identifiant));
    }

    @Override
    public List<PropositionDeRole> enAttente(IdentifiantEtablissement etablissement) {
        return propositions.values().stream().filter(p -> p.etablissement().equals(etablissement))
                .filter(PropositionDeRole::estEnAttente).toList();
    }

    @Override
    public Optional<PropositionDeRole> parIdentifiant(IdentifiantEtablissement etablissement, UUID identifiant) {
        return Optional.ofNullable(propositions.get(identifiant)).filter(p -> p.etablissement().equals(etablissement));
    }

    @Override
    public void enregistrer(PropositionDeRole proposition) {
        propositions.put(proposition.identifiant(), proposition);
    }

    public List<PropositionDeRole> toutes() {
        return List.copyOf(propositions.values());
    }
}
