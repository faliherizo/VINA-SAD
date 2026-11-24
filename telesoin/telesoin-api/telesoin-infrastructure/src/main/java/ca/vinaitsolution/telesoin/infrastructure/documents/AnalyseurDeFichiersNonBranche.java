package ca.vinaitsolution.telesoin.infrastructure.documents;

import ca.vinaitsolution.telesoin.domain.partenaire.AnalyseurDeFichiers;
import ca.vinaitsolution.telesoin.domain.partenaire.EtatDAnalyse;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire;

/**
 * L'analyseur livré par défaut (critère 8.4, ADR-0089) : aucun antivirus n'est branché tant que l'organisme n'en a
 * pas choisi un. Il répond « non analysé » pour chaque fichier, sans rien inventer; l'écran l'affiche tel quel et
 * l'acceptation d'une telle pièce est journalisée avec cet état.
 */
public class AnalyseurDeFichiersNonBranche implements AnalyseurDeFichiers {

    static final String DETAIL = "Aucun analyseur antivirus n'est branché : l'organisme doit en choisir un (ADR-0089).";

    @Override
    public PieceDeposeeParLePartenaire.Analyse analyser(String nomDuFichier, byte[] contenu) {
        return new PieceDeposeeParLePartenaire.Analyse(EtatDAnalyse.NON_ANALYSE, DETAIL);
    }
}
