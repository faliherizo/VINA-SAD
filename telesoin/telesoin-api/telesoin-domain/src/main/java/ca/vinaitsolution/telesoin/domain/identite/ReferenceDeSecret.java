package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Pattern;

/**
 * Désignation d'un secret, jamais le secret lui-même (devis 18.10, 18.12; ADR-0025).
 *
 * <p>La base et le dépôt ne contiennent que cette référence : {@code env:NOM_DE_VARIABLE}. La
 * valeur est fournie à l'exécution par l'orchestrateur, qui la tire du coffre de l'exploitant. Une
 * forme fermée plutôt qu'un texte libre : un exploitant pressé qui collerait le secret lui-même
 * dans le champ serait refusé, au lieu de l'écrire en clair dans la base et dans ses sauvegardes.
 */
public record ReferenceDeSecret(String valeur) {

    private static final Pattern FORME = Pattern.compile("env:([A-Z][A-Z0-9_]{2,127})");

    public ReferenceDeSecret {
        if (valeur == null || !FORME.matcher(valeur.strip()).matches()) {
            throw new RegleMetierViolee("refus.domaine.identite.secret-designe-env-nom-variable-majuscules",
                    "Le secret se désigne par « env:NOM_DE_VARIABLE » (majuscules, chiffres, "
                    + "soulignés) : la valeur elle-même ne s'inscrit jamais ici.");
        }
        valeur = valeur.strip();
    }

    /** Nom de la variable d'environnement qui porte le secret. */
    public String nomDeVariable() {
        return valeur.substring("env:".length());
    }
}
