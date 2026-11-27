package ca.vinaitsolution.telesoin.domain.partenaire;

/**
 * Port de lecture du second facteur d'un compte (critère 8.3, ADR-0141) : la règle d'un type de prestataire peut
 * l'exiger pour ouvrir le portail. Le module des partenaires ne lit pas les secrets lui-même.
 */
@FunctionalInterface
public interface SecondsFacteursDesComptes {

    /** Vrai si ce compte de connexion a un second facteur actif. */
    boolean actif(String compte);
}
