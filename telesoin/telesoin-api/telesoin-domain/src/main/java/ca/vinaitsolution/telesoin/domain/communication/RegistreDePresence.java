package ca.vinaitsolution.telesoin.domain.communication;

import java.util.Set;

/**
 * Qui est connecté en ce moment.
 *
 * <p>Port délibérément minuscule : la présence est la seule donnée de la plateforme qui soit
 * <strong>vraie une seconde et fausse la suivante</strong>. La conserver en base la rendrait fausse
 * au premier arrêt brutal — un onglet fermé, un réseau coupé, un serveur redémarré laissent des
 * personnes « en ligne » pour toujours. Elle vit donc là où vivent les connexions, et disparaît avec
 * elles.
 *
 * <p>Conséquence assumée : la présence ne survit pas au redémarrage, et ne se partage pas entre
 * plusieurs instances. C'est la même limite que celle du courtier de messages, et elle se lèvera au
 * même moment.
 */
public interface RegistreDePresence {

    boolean estEnLigne(String identifiantUtilisateur);

    /** Identifiants connectés, pour construire une liste sans interroger un par un. */
    Set<String> enLigne();
}
