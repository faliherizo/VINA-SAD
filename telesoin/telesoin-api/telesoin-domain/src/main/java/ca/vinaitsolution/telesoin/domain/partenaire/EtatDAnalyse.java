package ca.vinaitsolution.telesoin.domain.partenaire;

/**
 * Le verdict d'une analyse antivirus sur une pièce déposée par un partenaire (critère 8.4, ADR-0089). Sans analyseur
 * branché, le verdict est {@link #NON_ANALYSE} : rien n'est inventé.
 */
public enum EtatDAnalyse {
    NON_ANALYSE, SAIN, MENACE
}
