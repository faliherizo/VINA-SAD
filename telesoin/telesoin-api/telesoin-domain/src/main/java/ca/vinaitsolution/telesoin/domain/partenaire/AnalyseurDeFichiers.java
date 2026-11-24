package ca.vinaitsolution.telesoin.domain.partenaire;

/**
 * Port de l'analyse antivirus des fichiers reçus des partenaires (critère 8.4, ADR-0089). Le choix de l'analyseur est
 * une décision de l'organisme; l'implémentation livrée par défaut répond « non analysé » et n'invente aucun verdict.
 */
public interface AnalyseurDeFichiers {

    PieceDeposeeParLePartenaire.Analyse analyser(String nomDuFichier, byte[] contenu);
}
