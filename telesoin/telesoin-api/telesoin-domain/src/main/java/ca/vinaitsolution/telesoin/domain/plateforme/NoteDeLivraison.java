package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.time.LocalDate;
import java.util.List;

/**
 * FONC-S12 — une entrée des notes de livraison.
 *
 * <p>Chaque note nomme le commit qui l'a livrée : c'est ce qui la rend vérifiable. Une note sans
 * commit serait une affirmation; avec lui, on peut ouvrir le changement et constater ce qu'il fait.
 *
 * @param date       date du commit
 * @param commit     commit abrégé ou complet
 * @param titre      ce que la livraison apporte, tel que le commit le dit
 * @param references exigences et récits livrés (FONC-S08, DYN-04, US-103…); peut être vide
 */
public record NoteDeLivraison(LocalDate date, String commit, String titre, List<String> references) {

    public NoteDeLivraison {
        if (date == null) {
            throw new LivraisonInvalide("refus.domaine.plateforme.note-livraison-porte-date",
                    "Une note de livraison porte une date.");
        }
        if (commit == null || !VersionDeLApplication.COMMIT.matcher(commit).matches()) {
            throw new LivraisonInvalide("refus.domaine.plateforme.note-nommer-commit-git",
                    "La note « {{titre}} » doit nommer un commit git.",
                    ParametreDeRefus.texte("titre", String.valueOf(titre)));
        }
        if (titre == null || titre.isBlank()) {
            throw new LivraisonInvalide("refus.domaine.plateforme.note-commit-porte-titre",
                    "La note du commit {{commit}} porte un titre.",
                    ParametreDeRefus.texte("commit", String.valueOf(commit)));
        }
        if (references == null || references.stream().anyMatch(NoteDeLivraison::estVide)) {
            throw new LivraisonInvalide("refus.domaine.plateforme.references-note-commit-nommees",
                    "Les références de la note du commit {{commit}} sont nommées.",
                    ParametreDeRefus.texte("commit", String.valueOf(commit)));
        }
        references = List.copyOf(references);
    }

    private static boolean estVide(String reference) {
        return reference == null || reference.isBlank();
    }
}
