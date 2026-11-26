package ca.vinaitsolution.telesoin.domain.partage;

import java.util.Optional;
import java.util.Set;

/**
 * Ce qu'une liste ou une lecture peut montrer à la personne (FONC-T01, ADR-0007).
 *
 * <p>Un rôle limité à l'équipe ne s'exerce que sur les usagers confiés à ses équipes actives. La
 * portée est donc portée <em>jusqu'au dépôt</em>, qui la traduit en clause de requête : filtrer une
 * page déjà lue ferait mentir la pagination — une page de vingt-cinq lignes n'en montrerait que
 * trois, et le total annoncerait celles qu'on ne voit pas.
 *
 * <p>Une donnée sans équipe responsable relève de tout l'établissement : elle reste fermée à qui ne
 * tient sa permission que d'un rôle d'équipe, comme pour le traitement d'une alerte. L'ouvrir
 * reviendrait à faire de « sans équipe » une équipe dont tout le monde est membre.
 *
 * @param limiteeAuxEquipes vrai si seules les données de ces équipes sont visibles
 * @param equipes           équipes actives dont la personne est membre; vide si la portée couvre
 *                          l'établissement, ou si la personne n'est membre d'aucune équipe active
 */
public record PorteeDeLecture(boolean limiteeAuxEquipes, Set<IdentifiantEquipe> equipes) {

    public PorteeDeLecture {
        equipes = equipes == null ? Set.of() : Set.copyOf(equipes);
        if (!limiteeAuxEquipes && !equipes.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.partage.portee-etablissement-designe-aucune-equipe",
                    "Une portée d'établissement ne désigne aucune équipe.");
        }
    }

    /** Tout l'établissement du contexte : la portée des rôles de départ. */
    public static PorteeDeLecture toutLEtablissement() {
        return new PorteeDeLecture(false, Set.of());
    }

    /** Les seules données confiées à ces équipes. */
    public static PorteeDeLecture equipes(Set<IdentifiantEquipe> equipesDeLaPersonne) {
        return new PorteeDeLecture(true, equipesDeLaPersonne);
    }

    /** Vrai si une donnée dont l'équipe responsable est celle-ci est visible. */
    public boolean couvre(Optional<IdentifiantEquipe> equipeResponsable) {
        return !limiteeAuxEquipes || equipeResponsable.filter(equipes::contains).isPresent();
    }
}
