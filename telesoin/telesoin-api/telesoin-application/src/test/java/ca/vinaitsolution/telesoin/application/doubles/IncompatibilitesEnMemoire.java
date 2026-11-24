package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.identite.DepotIncompatibilitesDePermissions;
import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Doublure fidèle au port des incompatibilités (ADR-0082) : une règle levée reste inscrite avec sa levée,
 * mais n'est plus en vigueur; lever une règle d'un autre établissement ne fait rien.
 */
public class IncompatibilitesEnMemoire implements DepotIncompatibilitesDePermissions {

    private final List<IncompatibiliteDePermissions> declarees = new ArrayList<>();
    private final Map<UUID, SignatureDeVersion> levees = new HashMap<>();

    @Override
    public List<IncompatibiliteDePermissions> enVigueur(IdentifiantEtablissement etablissement) {
        return declarees.stream()
                .filter(regle -> regle.etablissement().equals(etablissement))
                .filter(regle -> !levees.containsKey(regle.identifiant()))
                .toList();
    }

    @Override
    public void declarer(IncompatibiliteDePermissions regle) {
        declarees.add(regle);
    }

    @Override
    public void lever(IdentifiantEtablissement etablissement, UUID identifiant, SignatureDeVersion levee) {
        declarees.stream()
                .filter(regle -> regle.etablissement().equals(etablissement) && regle.identifiant().equals(identifiant))
                .findFirst()
                .ifPresent(regle -> levees.putIfAbsent(identifiant, levee));
    }

    /** La levée inscrite d'une règle, s'il y en a une. */
    public SignatureDeVersion levee(UUID identifiant) {
        return levees.get(identifiant);
    }
}
