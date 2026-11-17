package ca.vinaitsolution.telesoin.domain.plateforme;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * FONC-S12 — ce que l'écran « Nouveautés » présente : la version servie, et ce que les livraisons
 * ont apporté, la plus récente d'abord.
 *
 * <p>Un même commit noté deux fois est refusé : deux notes divergentes pour un même changement
 * laisseraient choisir celle qu'on préfère croire.
 */
public record Nouveautes(VersionDeLApplication version, List<NoteDeLivraison> notes) {

    public Nouveautes {
        if (version == null || notes == null) {
            throw new LivraisonInvalide("Les nouveautés portent une version et des notes.");
        }
        Set<String> commits = new HashSet<>();
        for (NoteDeLivraison note : notes) {
            if (!commits.add(note.commit())) {
                throw new LivraisonInvalide("Le commit %s est noté deux fois.".formatted(note.commit()));
            }
        }
        // Tri stable : deux livraisons du même jour gardent l'ordre du fichier, celui de l'historique.
        notes = notes.stream().sorted(Comparator.comparing(NoteDeLivraison::date).reversed()).toList();
    }
}
