package ca.vinaitsolution.telesoin.domain.plateforme;

/**
 * Devis 15.3 (ADR-0038) — un élément d'une note de version : sa rubrique, le public à qui il
 * s'adresse et son texte.
 */
public record ElementDeNote(RubriqueDeNote rubrique, PublicDeLaNote publicVise, String texte) {

    public static final int LONGUEUR_DU_TEXTE = 1000;

    public ElementDeNote {
        if (rubrique == null || publicVise == null) {
            throw new NoteDeVersionInvalide("Un élément de la note porte une rubrique et un public.");
        }
        if (texte == null || texte.isBlank()) {
            throw new NoteDeVersionInvalide("Un élément de la note porte un texte.");
        }
        texte = texte.strip();
        if (texte.length() > LONGUEUR_DU_TEXTE) {
            throw new NoteDeVersionInvalide("Un élément de la note tient en %d caractères."
                    .formatted(LONGUEUR_DU_TEXTE));
        }
    }
}
