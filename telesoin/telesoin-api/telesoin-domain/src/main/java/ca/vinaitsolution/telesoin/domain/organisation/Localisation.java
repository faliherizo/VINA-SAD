package ca.vinaitsolution.telesoin.domain.organisation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Optional;

/**
 * Où un paramètre se lit : un territoire, et éventuellement l'une de ses unités (ADR-0024).
 *
 * <p>L'unité porte toujours son territoire : c'est lui qui prend le relais quand l'unité ne fixe
 * rien. Le connaître ici évite de relire la structure à chaque paramètre résolu.
 */
public record Localisation(String codeTerritoire, Optional<String> codeUnite) {

    public Localisation {
        if (codeTerritoire == null || codeTerritoire.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.organisation.parametre-local-lit-toujours-territoire",
                    "Un paramètre local se lit toujours dans un territoire.");
        }
        codeTerritoire = codeTerritoire.trim().toUpperCase();
        codeUnite = codeUnite == null ? Optional.empty() : codeUnite.map(code -> code.trim().toUpperCase());
    }

    public static Localisation duTerritoire(String codeTerritoire) {
        return new Localisation(codeTerritoire, Optional.empty());
    }

    public static Localisation deLUnite(PointDeService unite) {
        return new Localisation(unite.codeTerritoire(), Optional.of(unite.code()));
    }
}
