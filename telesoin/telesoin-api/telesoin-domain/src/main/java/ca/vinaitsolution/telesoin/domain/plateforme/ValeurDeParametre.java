package ca.vinaitsolution.telesoin.domain.plateforme;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Une valeur fixée pour un paramètre, à partir d'une date (DYN-05). Jamais modifiée : une nouvelle
 * valeur s'ajoute, et l'historique dit qui a fixé quoi, quand, et pour quand.
 */
public record ValeurDeParametre(CleDeModule module, String cle, String valeur, LocalDate effectifDu,
                                String auteur, Instant saisieA) {

    public ValeurDeParametre {
        if (module == null || cle == null || valeur == null || effectifDu == null || auteur == null
                || saisieA == null) {
            throw new ConfigurationInvalide("refus.domaine.plateforme.valeur-parametre-porte-module-cle-valeur-date",
                    "Une valeur de paramètre porte son module, sa clé, sa valeur, sa date d'effet, son auteur "
                    + "et son instant de saisie.");
        }
    }
}
