package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Qui peut tenir quelle visite d'une route, au-delà des compétences (critère 6.1 du Devis, ADR-0119) : la profession
 * de l'intervenant et sa qualité de prestataire externe, selon ce que l'établissement règle. Les deux règles sont
 * éteintes par défaut : les compétences seules en tiennent lieu, comme avant.
 *
 * <p>Un service réservé à des professions devient, pour l'optimiseur, une compétence de plus : la visite l'exige, et
 * seule la ressource d'une de ces professions la porte — l'optimiseur n'a rien à apprendre.
 *
 * @param professionsParService pour chaque service réservé, les professions qui le rendent; un service absent est
 *                              ouvert à toutes
 */
public record CompositionDesRoutes(boolean parProfession, boolean sansPrestatairesExternes,
                                   Map<IdentifiantValeur, Set<IdentifiantValeur>> professionsParService) {

    /** Ni profession, ni prestataire distingués. */
    public static final CompositionDesRoutes LIBRE = new CompositionDesRoutes(false, false, Map.of());

    /** Ce qui distingue un intervenant à router. */
    public record Categorie(Optional<IdentifiantValeur> profession, boolean externe) {

        public static final Categorie INCONNUE = new Categorie(Optional.empty(), false);

        public Categorie {
            profession = profession == null ? Optional.empty() : profession;
        }
    }

    public CompositionDesRoutes {
        professionsParService = professionsParService == null ? Map.of() : Map.copyOf(professionsParService);
    }

    /** L'intervenant entre-t-il au problème de routes? */
    public boolean admet(Categorie categorie) {
        return !(sansPrestatairesExternes && categorie.externe());
    }

    /** Les compétences de la ressource, et les services réservés que sa profession rend. */
    public Set<IdentifiantValeur> competencesDe(Set<IdentifiantValeur> competences, Categorie categorie) {
        if (!parProfession || categorie.profession().isEmpty()) {
            return competences;
        }
        Set<IdentifiantValeur> toutes = new HashSet<>(competences);
        professionsParService.forEach((service, professions) -> {
            if (professions.contains(categorie.profession().get())) {
                toutes.add(service);
            }
        });
        return Set.copyOf(toutes);
    }

    /** Les compétences que la visite exige, et son service s'il est réservé à des professions. */
    public Set<IdentifiantValeur> exigencesDe(Set<IdentifiantValeur> requises, IdentifiantValeur service) {
        if (!parProfession || !professionsParService.containsKey(service)) {
            return requises;
        }
        Set<IdentifiantValeur> toutes = new HashSet<>(requises);
        toutes.add(service);
        return Set.copyOf(toutes);
    }
}
