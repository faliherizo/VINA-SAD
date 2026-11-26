package ca.vinaitsolution.telesoin.domain.partage;

import java.time.Instant;

/** Intervalle temporel fermé, avec l'invariante {@code debut <= fin}. */
public record FenetreTemporelle(Instant debut, Instant fin) {

    public FenetreTemporelle {
        if (debut == null || fin == null) {
            throw new RegleMetierViolee("refus.domaine.partage.bornes-fenetre-temporelle-obligatoires",
                    "Les bornes d'une fenêtre temporelle sont obligatoires.");
        }
        if (fin.isBefore(debut)) {
            throw new RegleMetierViolee("refus.domaine.partage.fin-fenetre-temporelle-peut-preceder-son-debut",
                    "La fin d'une fenêtre temporelle ne peut pas précéder son début.");
        }
    }

    public boolean contient(Instant instant) {
        return instant != null && !instant.isBefore(debut) && !instant.isAfter(fin);
    }
}
