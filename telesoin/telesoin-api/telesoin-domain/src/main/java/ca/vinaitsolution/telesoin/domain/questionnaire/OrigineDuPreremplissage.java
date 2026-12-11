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

    /**
     * Ce qu'une valeur lue au dossier garde au plus : la longueur d'une réponse. Un plan ou une note plus longs se
     * coupent, et l'ellipse finale dit qu'ils l'ont été.
     */
    public static final int LONGUEUR_LUE_MAXIMALE = SaisieEnCours.LONGUEUR_MAXIMALE;

    private static final String ELLIPSE = "…";

    /**
     * La provenance d'un texte du dossier, ramené à ce qu'une réponse admet (US-614, ADR-0217) : sans blanc autour —
     * la saisie enregistre ses réponses ainsi, et une provenance qui ne leur serait plus égale tomberait au premier
     * enregistrement — et coupé, avec une ellipse, au-delà de {@link #LONGUEUR_LUE_MAXIMALE} caractères.
     */
    public static OrigineDuPreremplissage extrait(String source, String libelle, String texte,
                                                  Instant dateDeLaDonnee) {
        String propre = texte == null ? null : texte.strip();
        if (propre != null && propre.length() > LONGUEUR_LUE_MAXIMALE) {
            propre = propre.substring(0, LONGUEUR_LUE_MAXIMALE - ELLIPSE.length()).stripTrailing() + ELLIPSE;
        }
        return new OrigineDuPreremplissage(source, libelle, propre, dateDeLaDonnee);
    }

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
