package ca.vinaitsolution.telesoin.domain.antivirus;

/**
 * Ce qu'on fait d'un fichier que l'analyseur n'a pas pu analyser — aucun analyseur branché, service indisponible,
 * délai dépassé, fichier au-delà de sa limite (ADR-0094). Une menace n'est jamais admise, quelle que soit la règle;
 * un fichier sain l'est toujours. La règle est une donnée de configuration de la plateforme.
 */
public enum RegleDesFichiersNonAnalyses {

    /** Le fichier non analysé est refusé : l'expéditeur réessaiera quand l'analyseur répondra. */
    REFUSER,
    /** Le fichier non analysé est admis, et son état « non analysé » est conservé, affiché et journalisé. */
    ACCEPTER_EN_LE_SIGNALANT;

    /** Vrai si un fichier ainsi analysé peut entrer. */
    public boolean admet(Analyse analyse) {
        if (analyse.estUneMenace()) {
            return false;
        }
        return !analyse.estNonAnalysee() || this == ACCEPTER_EN_LE_SIGNALANT;
    }
}
