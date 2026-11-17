package ca.vinaitsolution.telesoin.domain.cyclevie;

import java.util.List;
import java.util.Set;

/**
 * Ce qu'un objet du code accepte d'un cycle de vie configuré (DYN-08) : les natures qu'il sait lire,
 * celles qui le clôturent, celle de son état initial, et le cycle qu'il suivait avant toute
 * configuration — qui reste celui de l'établissement tant que personne n'en publie un autre.
 */
public record ObjetACycleDeVie(String cle, Set<String> natures, Set<String> naturesTerminales,
                               String natureInitiale, DefinitionDeCycleDeVie.Contenu parDefaut) {

    public ObjetACycleDeVie {
        natures = Set.copyOf(natures);
        naturesTerminales = Set.copyOf(naturesTerminales);
        if (!natures.containsAll(naturesTerminales) || !natures.contains(natureInitiale)
                || naturesTerminales.contains(natureInitiale)) {
            throw new CycleDeVieInvalide("Les natures de « %s » sont incohérentes.".formatted(cle));
        }
    }

    public boolean estTerminale(String nature) {
        return naturesTerminales.contains(nature);
    }

    /** Natures dans un ordre stable, pour les listes de saisie. */
    public List<String> naturesTriees() {
        return natures.stream().sorted().toList();
    }
}
