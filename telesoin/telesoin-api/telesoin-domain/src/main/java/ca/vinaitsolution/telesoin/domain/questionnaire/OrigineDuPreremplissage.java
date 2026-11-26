package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/**
 * D'où vient une réponse préremplie (critère 4.4 du Devis) : la source du dossier, son libellé, la
 * valeur lue et la date de la donnée.
 *
 * <p>Une provenance n'a de sens que tant que la réponse est celle qui a été lue : modifiée par
 * l'intervenante, la réponse devient la sienne, et la provenance tombe.
 *
 * @param source      code de la source au catalogue (ex. {@code SANTE.ALLERGIES})
 * @param libelle     ce que l'écran affiche (« Allergies au dossier de santé »)
 * @param valeurLue   la valeur telle que lue au dossier
 * @param dateDeLaDonnee instant de la donnée : prise de la mesure, dernière mise à jour, ou lecture
 */
public record OrigineDuPreremplissage(String source, String libelle, String valeurLue, Instant dateDeLaDonnee) {

    public OrigineDuPreremplissage {
        if (source == null || source.isBlank() || libelle == null || libelle.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.provenance-nomme-sa-source",
                    "Une provenance nomme sa source.");
        }
        if (valeurLue == null || dateDeLaDonnee == null) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.provenance-porte-valeur-lue-sa-date",
                    "Une provenance porte la valeur lue et sa date.");
        }
    }
}
