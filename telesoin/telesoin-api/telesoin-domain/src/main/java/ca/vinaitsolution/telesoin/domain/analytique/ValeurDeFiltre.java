package ca.vinaitsolution.telesoin.domain.analytique;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * La valeur d'un filtre, déjà interprétée selon la nature de sa colonne (critère 11.3, ADR-0098).
 *
 * <p>Typée pour qu'elle ne soit jamais du texte transmis à la base : l'adaptateur la lie comme paramètre.
 */
public sealed interface ValeurDeFiltre {

    record Texte(String valeur) implements ValeurDeFiltre {
    }

    record Nombre(BigDecimal valeur) implements ValeurDeFiltre {
    }

    record Jour(LocalDate valeur) implements ValeurDeFiltre {
    }

    record Booleen(boolean valeur) implements ValeurDeFiltre {
    }
}
