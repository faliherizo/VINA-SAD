package ca.vinaitsolution.telesoin.infrastructure.antivirus;

import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.antivirus.AnalyseurDeFichiers;

/**
 * L'analyseur livré par défaut (critères 3.7 et 8.4, ADR-0089, ADR-0094) : aucun antivirus n'est branché tant que la
 * configuration n'en désigne pas un ({@code telesoin.antivirus.clamav.hote} vide). Il répond « non analysé » pour
 * chaque fichier, sans rien inventer; la règle des fichiers non analysés décide alors de les admettre en le signalant
 * ou de les refuser.
 */
public class AnalyseurDeFichiersNonBranche implements AnalyseurDeFichiers {

    static final String DETAIL = "Aucun analyseur antivirus n'est branché : l'organisme doit en choisir un (ADR-0089).";

    @Override
    public Analyse analyser(String nomDuFichier, byte[] contenu) {
        return Analyse.nonAnalysee(DETAIL);
    }
}
