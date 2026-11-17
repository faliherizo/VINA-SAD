package ca.vinaitsolution.telesoin.domain.plateforme;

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
            throw new LivraisonInvalide("Une note de livraison porte une date.");
        }
        if (commit == null || !VersionDeLApplication.COMMIT.matcher(commit).matches()) {
            throw new LivraisonInvalide("La note « %s » doit nommer un commit git.".formatted(titre));
        }
        if (titre == null || titre.isBlank()) {
            throw new LivraisonInvalide("La note du commit %s porte un titre.".formatted(commit));
        }
        if (references == null || references.stream().anyMatch(NoteDeLivraison::estVide)) {
            throw new LivraisonInvalide("Les références de la note du commit %s sont nommées."
                    .formatted(commit));
        }
        references = List.copyOf(references);
    }

    private static boolean estVide(String reference) {
        return reference == null || reference.isBlank();
    }
}
