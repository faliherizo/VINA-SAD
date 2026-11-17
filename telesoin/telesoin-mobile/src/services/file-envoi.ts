import AsyncStorage from '@react-native-async-storage/async-storage';

import { MesureEnAttente, Parametre } from './contrats';

/**
 * File d'envoi locale.
 *
 * <p>C'est la raison d'être de l'application native, et la réponse à la question 4 de l'avis : une
 * mesure prise hors réseau est conservée sur l'appareil, puis transmise au rétablissement de la
 * connexion — <strong>en conservant son heure réelle de prise</strong>. Sans cela, une mesure prise
 * le mardi et transmise le jeudi serait comptée comme une mesure du jeudi, et l'occurrence attendue
 * du mardi resterait « non prise » à tort. Toute la distinction demandée à la question 5 en dépend.
 *
 * <p>Rien d'autre n'est conservé sur l'appareil : ni historique, ni seuil, ni alerte. La file est
 * purgée dès l'accusé de réception du serveur.
 */

const CLE_FILE = 'telesoin.file-envoi';
const TENTATIVES_MAXIMUM = 50;

export async function lireLaFile(): Promise<readonly MesureEnAttente[]> {
  try {
    const brut = await AsyncStorage.getItem(CLE_FILE);
    const file = brut ? (JSON.parse(brut) as MesureEnAttente[]) : [];
    /*
     * Une entrée sans dossier vient d'une version antérieure au champ « usager ». On l'écarte.
     *
     * L'attribuer au dossier courant serait un pari sur l'identité d'une personne : la garder
     * risquerait de déposer un relevé dans le dossier d'un tiers, ce qui est plus grave que de
     * perdre un relevé de développement. Le choix se fait ici, une fois, plutôt qu'à chaque
     * lecture de la file.
     */
    return file.filter((mesure) => typeof mesure.usager === 'string' && mesure.usager.length > 0);
  } catch {
    // Une file illisible ne doit pas empêcher l'usager de saisir : on repart d'une file vide.
    return [];
  }
}

export async function mettreEnAttente(
  usager: string,
  parametre: Parametre,
  valeur: number,
  priseA: Date,
): Promise<MesureEnAttente> {
  const mesure: MesureEnAttente = {
    // Le dossier entre dans la clé locale : deux personnes suivies depuis le même appareil peuvent
    // prendre la même mesure à la même seconde, et l'une écraserait l'autre.
    identifiantLocal: `${usager}-${priseA.getTime()}-${parametre}`,
    usager,
    parametre,
    valeur,
    priseA: priseA.toISOString(),
    tentatives: 0,
  };

  const file = await lireLaFile();
  await ecrire([...file.filter((en) => en.identifiantLocal !== mesure.identifiantLocal), mesure]);
  return mesure;
}

/**
 * Efface de l'appareil tout ce qui attend d'être transmis pour un dossier.
 *
 * <p>Appelée quand le serveur répond que le dossier n'existe plus — notamment après sa destruction
 * sur instruction de l'organisme (Contrat 10.23.06) : des mesures de cette personne gardées sur le
 * téléphone seraient une copie de renseignements de santé que plus rien ne justifie, et que le
 * fournisseur s'est engagé à ne pas conserver.
 */
export async function oublierLeDossier(usager: string): Promise<void> {
  const file = await lireLaFile();
  await ecrire(file.filter((mesure) => mesure.usager !== usager));
}

export async function retirer(identifiantLocal: string): Promise<void> {
  const file = await lireLaFile();
  await ecrire(file.filter((mesure) => mesure.identifiantLocal !== identifiantLocal));
}

/**
 * Comptabilise un échec d'envoi. Au-delà d'un nombre de tentatives, la mesure est abandonnée : une
 * mesure vieille de plusieurs semaines n'a plus d'intérêt clinique, et une file qui grossit sans fin
 * finit par empêcher l'application de démarrer.
 */
export async function marquerUnEchec(identifiantLocal: string): Promise<void> {
  const file = await lireLaFile();
  await ecrire(
    file
      .map((mesure) =>
        mesure.identifiantLocal === identifiantLocal
          ? { ...mesure, tentatives: mesure.tentatives + 1 }
          : mesure,
      )
      .filter((mesure) => mesure.tentatives < TENTATIVES_MAXIMUM),
  );
}

async function ecrire(file: readonly MesureEnAttente[]): Promise<void> {
  await AsyncStorage.setItem(CLE_FILE, JSON.stringify(file));
}
