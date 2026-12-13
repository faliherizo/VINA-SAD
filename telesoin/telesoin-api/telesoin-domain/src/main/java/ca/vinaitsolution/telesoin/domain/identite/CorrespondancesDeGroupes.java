package ca.vinaitsolution.telesoin.domain.identite;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Les correspondances en vigueur d'un établissement, et ce qu'elles proposent pour un jeton (ADR-0249).
 */
public record CorrespondancesDeGroupes(List<CorrespondanceDeGroupe> enVigueur) {

    public CorrespondancesDeGroupes {
        enVigueur = enVigueur == null ? List.of() : List.copyOf(enVigueur);
    }

    /**
     * Les rôles que ces groupes proposent, chacun avec le premier groupe qui le propose, hors rôles déjà détenus. Un
     * rôle proposé par deux groupes n'est proposé qu'une fois.
     */
    public Map<IdentifiantRole, String> proposes(Collection<String> groupes, Set<IdentifiantRole> dejaDetenus) {
        Map<IdentifiantRole, String> proposes = new LinkedHashMap<>();
        for (CorrespondanceDeGroupe correspondance : enVigueur) {
            if (groupes.contains(correspondance.groupe()) && !dejaDetenus.contains(correspondance.role())) {
                proposes.putIfAbsent(correspondance.role(), correspondance.groupe());
            }
        }
        return proposes;
    }

    /** Ce groupe propose-t-il déjà ce rôle ? Une seconde déclaration identique n'ajouterait rien. */
    public boolean relieDeja(String groupe, IdentifiantRole role) {
        return enVigueur.stream().anyMatch(correspondance -> correspondance.relie(groupe, role));
    }
}
