package ca.vinaitsolution.telesoin.infrastructure.web;

import io.swagger.v3.core.jackson.TypeNameResolver;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Nomme le schéma OpenAPI d'un type imbriqué par son type englobant : {@code ActivationController.DemandeDActivation}.
 *
 * <p>Pourquoi : chaque contrôleur déclare ses corps de requête et de réponse en enregistrements imbriqués, et beaucoup
 * portent le même nom court ({@code Demande}, {@code DemandeMotif}, {@code DemandeDActivation}…). Nommés par leur nom
 * court, ils se confondaient en un seul schéma — 265 corps disparus de la description : elle attribuait à
 * {@code POST /api/activation} le corps d'un gabarit de plan ({@code code}, {@code version}), et l'intégrateur — ou
 * l'analyse ZAP du 2026-12-12 — envoyait un corps que le serveur refuse. Le nom pleinement qualifié lèverait aussi
 * l'ambiguïté, au prix de noms illisibles; le type englobant suffit, puisqu'un type ne déclare pas deux types imbriqués
 * du même nom.
 *
 * <p>Deux types de premier niveau homonymes dans deux paquets restent possibles (le domaine en compte). Plutôt que d'en
 * laisser un effacer l'autre en silence, le second refuse son nom : la description ne s'engendre plus, et l'essai qui la
 * lit échoue en nommant les deux types. Seuls les types de Télésoin sont concernés; ceux des bibliothèques gardent le
 * nom que leur donne swagger-core.
 */
final class NomsDeSchemasQualifies extends TypeNameResolver {

    private static final String PAQUET_DE_TELESOIN = "ca.vinaitsolution.telesoin";

    private final Map<String, Class<?>> attribues = new ConcurrentHashMap<>();

    @Override
    protected String getNameOfClass(Class<?> type) {
        if (!type.getPackageName().startsWith(PAQUET_DE_TELESOIN)) {
            return super.getNameOfClass(type);
        }
        String nom = nomQualifie(type);
        Class<?> titulaire = attribues.putIfAbsent(nom, type);
        if (titulaire != null && titulaire != type) {
            throw new SchemasHomonymes(nom, titulaire, type);
        }
        return nom;
    }

    private static String nomQualifie(Class<?> type) {
        Class<?> englobant = type.getEnclosingClass();
        return englobant == null ? type.getSimpleName() : nomQualifie(englobant) + "." + type.getSimpleName();
    }

    /** Deux types distincts réclament le même nom de schéma : l'un effacerait l'autre de la description. */
    static final class SchemasHomonymes extends IllegalStateException {

        SchemasHomonymes(String nom, Class<?> titulaire, Class<?> demandeur) {
            super("Schéma OpenAPI « " + nom + " » réclamé par " + titulaire.getName() + " et " + demandeur.getName()
                    + " : renommer l'un des deux, ou lui donner un nom par @Schema(name = …).");
        }
    }
}
