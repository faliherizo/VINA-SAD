package ca.vinaitsolution.telesoin.domain.antivirus;

/**
 * Le verdict d'une analyse antivirus sur un fichier reçu : pièce déposée par un partenaire (critère 8.4, ADR-0089) ou
 * pièce jointe au dossier (critère 3.7, ADR-0061, ADR-0094). Sans analyseur branché, ou s'il n'a pas pu se
 * prononcer, le verdict est {@link #NON_ANALYSE} : rien n'est inventé.
 */
public enum EtatDAnalyse {
    NON_ANALYSE, SAIN, MENACE
}
