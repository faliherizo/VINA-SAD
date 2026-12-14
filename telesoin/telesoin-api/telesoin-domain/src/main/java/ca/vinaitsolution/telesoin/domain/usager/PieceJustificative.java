package ca.vinaitsolution.telesoin.domain.usager;

/**
 * La pièce qui établit la qualité d'un représentant (US-646, ADR-0263) : sa nature — jugement de tutelle, mandat de
 * protection homologué, acte de naissance… — et sa référence au dossier. La pièce elle-même est versée au dossier par
 * les voies existantes; ce qui se retient ici est ce qui permet de la retrouver et de la revoir.
 */
public record PieceJustificative(String nature, String reference) {

    static final int LONGUEUR_MAXIMALE = 200;

    public PieceJustificative {
        nature = nature == null ? "" : nature.strip();
        reference = reference == null ? "" : reference.strip();
        if (nature.isEmpty() || reference.isEmpty() || nature.length() > LONGUEUR_MAXIMALE
                || reference.length() > LONGUEUR_MAXIMALE) {
            throw new PieceJustificativeInvalide();
        }
    }
}
