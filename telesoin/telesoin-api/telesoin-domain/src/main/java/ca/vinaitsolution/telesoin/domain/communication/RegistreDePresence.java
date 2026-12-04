package ca.vinaitsolution.telesoin.domain.communication;

import java.util.Set;

/**
 * Qui est connecté en ce moment.
 *
 * <p>Port délibérément minuscule : la présence est la seule donnée de la plateforme qui soit
 * <strong>vraie une seconde et fausse la suivante</strong>. Elle naît des connexions temps réel
 * elles-mêmes et disparaît avec elles : jamais d'un « dernier accès », qui retarde la vérité.
 *
 * <p>Une seule instance de l'API la tient en mémoire; plusieurs la partagent par une table que chacune
 * renouvelle, et d'où les connexions d'une instance arrêtée sans prévenir sortent d'elles-mêmes passé
 * leur validité (ADR-0191). Le contrat est le même : une personne est en ligne tant qu'une de ses
 * connexions est ouverte, sur n'importe quelle instance.
 */
public interface RegistreDePresence {

    boolean estEnLigne(String identifiantUtilisateur);

    /** Identifiants connectés, pour construire une liste sans interroger un par un. */
    Set<String> enLigne();
}
