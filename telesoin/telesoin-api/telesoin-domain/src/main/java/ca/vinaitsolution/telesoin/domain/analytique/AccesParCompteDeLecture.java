package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Optional;

/**
 * Port de lecture des vues analytiques <strong>sous le compte de lecture lui-même</strong> (critère 11.3,
 * ADR-0098) : c'est la base qui vérifie le mot de passe et qui cloisonne, non l'application. Le flux OData ne lit
 * donc rien qu'un outil de BI branché directement sur la base avec le même compte ne lirait pas.
 */
public interface AccesParCompteDeLecture {

    /**
     * L'établissement de ce compte, si la base accepte ces identifiants et que le compte a un accès actif; vide
     * sinon, sans dire lequel des deux a manqué.
     */
    Optional<IdentifiantEtablissement> authentifier(NomDeCompteDeLecture nom, MotDePasseDeLecture motDePasse);

    ResultatAnalytique lire(NomDeCompteDeLecture nom, MotDePasseDeLecture motDePasse, RequeteAnalytique requete,
                            PageDeLecture page);
}
