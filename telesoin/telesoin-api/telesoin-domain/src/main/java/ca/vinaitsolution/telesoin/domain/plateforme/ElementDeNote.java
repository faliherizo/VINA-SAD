package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;

/**
 * Devis 15.3 (ADR-0038) — un élément d'une note de version : sa rubrique, le public à qui il
 * s'adresse et son texte.
 *
 * @param texteAnglais version anglaise facultative, rédigée par l'exploitation (critère 1.2, ADR-0122);
 *                     {@code null} si elle ne l'est pas
 */
public record ElementDeNote(RubriqueDeNote rubrique, PublicDeLaNote publicVise, String texte, String texteAnglais) {

    public static final int LONGUEUR_DU_TEXTE = 1000;

    public ElementDeNote {
        if (rubrique == null || publicVise == null) {
            throw new NoteDeVersionInvalide("refus.domaine.plateforme.element-note-porte-rubrique-public",
                    "Un élément de la note porte une rubrique et un public.");
        }
        if (texte == null || texte.isBlank()) {
            throw new NoteDeVersionInvalide("refus.domaine.plateforme.element-note-porte-texte",
                    "Un élément de la note porte un texte.");
        }
        texte = texte.strip();
        if (texte.length() > LONGUEUR_DU_TEXTE) {
            throw new NoteDeVersionInvalide("refus.domaine.plateforme.element-note-tient-caracteres",
                    "Un élément de la note tient en {{longueurDuTexte}} caractères.",
                    ParametreDeRefus.nombre("longueurDuTexte", LONGUEUR_DU_TEXTE));
        }
        texteAnglais = ContenuDeLaNote.facultatif(texteAnglais, LONGUEUR_DU_TEXTE, "Le texte anglais d'un élément");
    }

    /** Un élément sans version anglaise. */
    public ElementDeNote(RubriqueDeNote rubrique, PublicDeLaNote publicVise, String texte) {
        this(rubrique, publicVise, texte, null);
    }
}
