package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.Map;
import java.util.Set;

/** Profession et qualité de prestataire externe des intervenants à router (critère 6.1, ADR-0119). */
@FunctionalInterface
public interface CategoriesDesIntervenants {

    /** Aucune catégorie connue : chacun est interne, sans profession. */
    CategoriesDesIntervenants AUCUNE = (contexte, intervenants) -> Map.of();

    /** Un intervenant absent de la réponse est tenu pour interne et sans profession. */
    Map<String, CompositionDesRoutes.Categorie> deChacun(ContexteAutorisation contexte, Set<String> intervenants);
}
