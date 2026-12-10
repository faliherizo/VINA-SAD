package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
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
 *
 * <p>Devis 15.3 (ADR-0038) — s'y ajoutent les notes de version parues, annoncées avant leur date
 * d'effet : la plus lointaine date d'effet d'abord, pour que la prochaine mise à jour soit en tête.
 *
 * @param annonces notes de version publiées et parues ce jour
 */
public record Nouveautes(VersionDeLApplication version, List<NoteDeLivraison> notes, List<NoteDeVersion> annonces) {

    public Nouveautes {
        if (version == null || notes == null || annonces == null) {
            throw new LivraisonInvalide("refus.domaine.plateforme.nouveautes-portent-version-notes",
                    "Les nouveautés portent une version et des notes.");
        }
        Set<String> commits = new HashSet<>();
        for (NoteDeLivraison note : notes) {
            if (!commits.add(note.commit())) {
                throw new LivraisonInvalide("refus.domaine.plateforme.commit-note-deux-fois",
                        "Le commit {{commit}} est noté deux fois.",
                        ParametreDeRefus.texte("commit", String.valueOf(note.commit())));
            }
        }
        // Tri stable : deux livraisons du même jour gardent l'ordre du fichier, celui de l'historique.
        notes = notes.stream().sorted(Comparator.comparing(NoteDeLivraison::date).reversed()).toList();
        annonces = annonces.stream()
                .sorted(Comparator.comparing((NoteDeVersion note) -> note.contenu().dateDEffet()).reversed())
                .toList();
    }

    /** Sans note de version : la forme d'avant le critère 15.3. */
    public Nouveautes(VersionDeLApplication version, List<NoteDeLivraison> notes) {
        this(version, notes, List.of());
    }
}
