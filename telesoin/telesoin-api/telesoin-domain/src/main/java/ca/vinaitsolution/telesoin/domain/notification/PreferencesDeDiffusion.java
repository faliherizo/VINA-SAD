package ca.vinaitsolution.telesoin.domain.notification;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Le choix, par l'établissement, des canaux par lesquels part chaque sujet (ADR-0095) : une donnée de configuration,
 * jamais une condition du code métier.
 */
public interface PreferencesDeDiffusion {

    boolean diffuse(IdentifiantEtablissement etablissement, SujetDeNotification sujet, Canal canal);
}
