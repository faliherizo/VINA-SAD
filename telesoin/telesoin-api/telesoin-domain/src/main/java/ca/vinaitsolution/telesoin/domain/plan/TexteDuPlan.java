package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Optional;

/**
 * Bornes des textes saisis dans un plan d'intervention (critère 4.2 du Devis, ADR-0030).
 *
 * <p>Les bornes sont celles des colonnes (Liquibase 077) : un texte trop long est refusé avec la règle
 * en clair plutôt que tronqué par la base, ce qui ferait dire au plan moins que ce qui a été écrit.
 */
final class TexteDuPlan {

    private TexteDuPlan() {
    }

    /** Texte obligatoire, sans espaces de bord. */
    static String exiger(String valeur, String nom, int maximum) {
        return facultatif(valeur, nom, maximum)
                .orElseThrow(() -> new RegleMetierViolee("refus.domaine.plan.obligatoire",
                        "{{nom}} est obligatoire.",
                        ParametreDeRefus.texte("nom", String.valueOf(nom))));
    }

    /** Texte facultatif déjà enveloppé; {@code null} vaut absent. */
    static Optional<String> facultatif(Optional<String> valeur, String nom, int maximum) {
        return valeur == null ? Optional.empty() : facultatif(valeur.orElse(null), nom, maximum);
    }

    /** Texte facultatif : vide ou blanc vaut absent. */
    static Optional<String> facultatif(String valeur, String nom, int maximum) {
        if (valeur == null || valeur.isBlank()) {
            return Optional.empty();
        }
        String nettoye = valeur.strip();
        if (nettoye.length() > maximum) {
            throw new RegleMetierViolee("refus.domaine.plan.depasse-caracteres",
                    "{{nom}} dépasse {{maximum}} caractères.",
                    ParametreDeRefus.texte("nom", String.valueOf(nom)),
                    ParametreDeRefus.texte("maximum", String.valueOf(maximum)));
        }
        return Optional.of(nettoye);
    }
}
