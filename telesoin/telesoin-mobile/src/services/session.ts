import AsyncStorage from '@react-native-async-storage/async-storage';

import { Configuration, configurer } from './api';

/**
 * Session choisie, conservée sur l'appareil.
 *
 * <p>Une personne âgée ne rouvre pas une session à chaque fois qu'elle prend son téléphone : si
 * l'application redemandait qui elle est, la plupart des mesures ne seraient jamais transmises.
 * Le choix est donc gardé jusqu'à ce qu'elle se déconnecte.
 *
 * <p>Rien de secret n'est conservé : ni mot de passe, ni jeton. La session elle-même vit dans un
 * témoin <em>HttpOnly</em> tenu par la pile réseau du système, que le code de l'application ne peut
 * pas lire. Ce qui est écrit ici — un identifiant, un établissement, une liste de rôles — sert à
 * l'affichage et au choix de l'adresse, jamais à s'autoriser : c'est le serveur qui relit le témoin
 * et décide. Le jour où la fédération d'identité remplacera le mot de passe, rien ne changera ici.
 */

const CLE_SESSION = 'telesoin.session';

export interface Session extends Configuration {
  readonly nomAffichage: string;
  /**
   * Vrai tant que le mot de passe provisoire n'a pas été changé.
   *
   * <p>Conservé dans la session locale pour que l'exigence survive à la fermeture de
   * l'application : quelqu'un qui la referme au moment où on la lui demande la rouvrirait sinon
   * avec son mot de passe provisoire, indéfiniment.
   */
  readonly motDePasseAChanger?: boolean;
}

export async function restaurerLaSession(): Promise<Session | null> {
  try {
    const brut = await AsyncStorage.getItem(CLE_SESSION);
    if (!brut) {
      return null;
    }
    const session = JSON.parse(brut) as Session;
    // Une session écrite par une version antérieure peut ne pas porter tous les champs : la
    // rejeter vaut mieux que de laisser l'application émettre des requêtes sans identité.
    if (!session.identifiantUtilisateur || !session.racineApi) {
      return null;
    }
    configurer(session);
    return session;
  } catch {
    return null;
  }
}

/**
 * Fixe l'identité sans ouvrir de session.
 *
 * <p>Nécessaire au proche aidant : pour savoir <em>qui</em> il accompagne, il faut d'abord
 * interroger le serveur en son nom — donc porter son identité avant que la session existe.
 */
export function preparerLIdentite(identite: Configuration): void {
  configurer(identite);
}

export async function ouvrirLaSession(session: Session): Promise<void> {
  configurer(session);
  await AsyncStorage.setItem(CLE_SESSION, JSON.stringify(session));
}

/**
 * Ferme la session.
 *
 * <p>La file d'envoi n'est <strong>pas</strong> vidée : des mesures prises hors réseau y attendent
 * peut-être, et les effacer parce que la personne s'est déconnectée perdrait des relevés qu'elle
 * croit enregistrés. Elles repartiront à la prochaine ouverture.
 */
export async function fermerLaSession(): Promise<void> {
  await AsyncStorage.removeItem(CLE_SESSION);
}
