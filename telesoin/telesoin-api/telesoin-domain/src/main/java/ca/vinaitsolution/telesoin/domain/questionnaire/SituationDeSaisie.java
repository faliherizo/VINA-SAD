package ca.vinaitsolution.telesoin.domain.questionnaire;

import java.util.Optional;
import java.util.Set;

/**
 * Situation dans laquelle un formulaire serait rempli (critère 4.9 du Devis) : qui le remplit, à
 * quel titre, pour quel usager et dans quel contexte.
 *
 * <p>Chaque dimension est lue au dossier par la couche application — profession au profil, rôles au
 * contexte d'autorisation, services de l'unité de rattachement, programmes et territoire de l'usager
 * — sauf le contexte d'intervention, que l'intervenante déclare en ouvrant la saisie.
 */
public record SituationDeSaisie(Optional<String> profession, Set<String> roles, Set<String> services,
                                Set<String> programmes, Optional<String> territoire, Optional<String> contexte) {

    public SituationDeSaisie {
        profession = profession == null ? Optional.empty() : profession;
        roles = roles == null ? Set.of() : Set.copyOf(roles);
        services = services == null ? Set.of() : Set.copyOf(services);
        programmes = programmes == null ? Set.of() : Set.copyOf(programmes);
        territoire = territoire == null ? Optional.empty() : territoire;
        contexte = contexte == null ? Optional.empty() : contexte;
    }

    /** Situation inconnue : seuls les outils universels s'y appliquent. */
    public static SituationDeSaisie inconnue() {
        return new SituationDeSaisie(Optional.empty(), Set.of(), Set.of(), Set.of(), Optional.empty(),
                Optional.empty());
    }
}
