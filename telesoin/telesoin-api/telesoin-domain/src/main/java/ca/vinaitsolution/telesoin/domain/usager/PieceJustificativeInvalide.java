package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Une pièce justificative se décrit par sa nature et sa référence au dossier, toutes deux obligatoires et bornées (US-646).
 */
public class PieceJustificativeInvalide extends RegleMetierViolee {

    public PieceJustificativeInvalide() {
        super("refus.domaine.usager.piece-justificative-invalide",
                "Une pièce justificative porte sa nature et sa référence, de 200 caractères au plus chacune.");
    }
}
