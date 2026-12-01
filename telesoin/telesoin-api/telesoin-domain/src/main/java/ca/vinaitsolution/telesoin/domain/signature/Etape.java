package ca.vinaitsolution.telesoin.domain.signature;

/**
 * La nature d'un acte de signature (ADR-0041, ADR-0173) : liste fermée, propre au code — combien d'étapes,
 * dans quel ordre et pour quels groupes se configure par la règle (le circuit), non par cette liste.
 */
public enum Etape {
    /** L'auteur signe son document. */
    SIGNATURE,
    /** Une autre personne, du groupe exigé, cosigne à son étape du circuit. */
    COSIGNATURE,
    /** Une autre personne, du groupe exigé, approuve à son étape du circuit. */
    APPROBATION;

    /** Le nom de la nature, tel qu'un refus le cite. */
    static String nom(Etape etape) {
        return etape == COSIGNATURE ? "cosignature" : "approbation";
    }
}
