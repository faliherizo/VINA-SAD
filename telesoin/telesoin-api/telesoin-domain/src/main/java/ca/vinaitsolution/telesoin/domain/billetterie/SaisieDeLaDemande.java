package ca.vinaitsolution.telesoin.domain.billetterie;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Ce que le demandeur écrit en ouvrant une demande de soutien (Devis 14.1; ADR-0105) : la catégorie, un objet court,
 * la description du problème « de façon à orienter l'intervention » (Contrat 10.19.04) et la gravité qu'il perçoit.
 */
public record SaisieDeLaDemande(CategorieDeDemande categorie, String objet, String description,
                                PrioriteDeSoutien graviteDeclaree) {

    public static final int LONGUEUR_DE_L_OBJET = 200;
    public static final int LONGUEUR_DE_LA_DESCRIPTION = 4000;

    public SaisieDeLaDemande {
        if (categorie == null || graviteDeclaree == null) {
            throw new RegleMetierViolee("refus.domaine.billetterie.demande-soutien-porte-categorie-gravite-declaree",
                    "Une demande de soutien porte sa catégorie et la gravité déclarée.");
        }
        objet = objet == null ? "" : objet.strip();
        description = description == null ? "" : description.strip();
        if (objet.isEmpty() || objet.length() > LONGUEUR_DE_L_OBJET) {
            throw new RegleMetierViolee("refus.domaine.billetterie.objet-demande-soutien-compte-1-caracteres",
                    "L'objet d'une demande de soutien compte de 1 à {{longueurDeLObjet}} caractères.",
                    ParametreDeRefus.texte("longueurDeLObjet", String.valueOf(LONGUEUR_DE_L_OBJET)));
        }
        if (description.isEmpty() || description.length() > LONGUEUR_DE_LA_DESCRIPTION) {
            throw new RegleMetierViolee("refus.domaine.billetterie.description-demande-soutien-compte-1-caracteres",
                    "La description d'une demande de soutien compte de 1 à {{longueurDeLaDescription}} caractères.",
                    ParametreDeRefus.texte("longueurDeLaDescription", String.valueOf(LONGUEUR_DE_LA_DESCRIPTION)));
        }
    }
}
