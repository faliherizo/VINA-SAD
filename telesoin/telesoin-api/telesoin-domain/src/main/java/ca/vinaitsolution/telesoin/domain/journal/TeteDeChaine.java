package ca.vinaitsolution.telesoin.domain.journal;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Dernier maillon scellé du journal d'un établissement : son rang et son empreinte.
 *
 * <p>Conservée à part des entrées, elle révèle une fin de journal tronquée : supprimer les
 * dernières entrées laisse une chaîne cohérente, mais plus courte que ce que la tête annonce.
 */
public record TeteDeChaine(long rang, Empreinte empreinte) {

    public TeteDeChaine {
        if (rang < 0) {
            throw new RegleMetierViolee("refus.domaine.journal.rang-tete-chaine-jamais-negatif",
                    "Le rang d'une tête de chaîne n'est jamais négatif.");
        }
        if (empreinte == null) {
            throw new RegleMetierViolee("refus.domaine.journal.tete-chaine-porte-toujours-empreinte",
                    "Une tête de chaîne porte toujours son empreinte.");
        }
    }

    /** Avant toute entrée scellée : rang zéro, empreinte d'origine. */
    public static TeteDeChaine origine() {
        return new TeteDeChaine(0, Empreinte.origine());
    }

    /** Scelle l'entrée à la suite de cette tête : elle prend le rang suivant et porte son empreinte. */
    public MaillonDuJournal sceller(EntreeJournal entree, FonctionDEmpreinte fonction) {
        long suivant = rang + 1;
        return new MaillonDuJournal(suivant, entree, empreinte,
                fonction.calculer(MaillonDuJournal.formeCanonique(suivant, entree, empreinte)));
    }
}
