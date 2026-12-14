/**
 * Libellés de la remise de l'invitation en personne (US-644), en fr-CA et en en-CA : l'écran n'écrit aucune phrase
 * lui-même. L'écran se montre à l'usager : chaque phrase dit quoi faire, sans jargon.
 */

export type LangueDeLaRemise = 'fr-CA' | 'en-CA';

export interface LibellesDeLaRemise {
  readonly titre: string;
  readonly explication: string;
  readonly remettre: string;
  readonly reemettre: string;
  readonly avisDeReemission: string;
  readonly enCours: string;
  readonly horsLigne: string;
  readonly compteSuspendu: string;
  readonly lienRefuse: string;
  readonly uneSeuleFois: string;
  readonly consigne: string;
  readonly code: string;
  readonly lien: string;
  readonly alternativeQr: string;
  readonly echeance: (le: string) => string;
  readonly reemise: string;
  readonly remiseFaite: string;
  readonly retiree: string;
}

const FR: LibellesDeLaRemise = {
  titre: 'Accès au portail de l’usager',
  explication: 'Remettez à la personne, ici même, l’invitation à ouvrir son compte du portail : un code QR à lire '
    + 'avec son téléphone et un code de remise. Ils s’affichent une seule fois et ne sont gardés nulle part sur cet '
    + 'appareil.',
  remettre: 'Remettre l’invitation au portail en personne',
  reemettre: 'Réémettre l’invitation au portail en personne',
  avisDeReemission: 'Une invitation est déjà active, ou le compte est ouvert : la réémission révoque l’invitation '
    + 'précédente, et l’activation remplacera le mot de passe.',
  enCours: 'Émission de l’invitation…',
  horsLigne: 'Sans réseau, l’invitation ne peut pas être émise : elle naît sur le serveur, et son code ne doit '
    + 'jamais attendre sur l’appareil. Réessayez au retour du réseau, ou remettez-la depuis le poste.',
  compteSuspendu: 'Le compte du portail de cette personne est suspendu : une invitation ne le rouvre pas. '
    + 'Voyez l’équipe de l’établissement.',
  lienRefuse: 'Le lien d’activation reçu ne mène pas à la page d’activation de la plateforme : il n’est pas affiché.',
  uneSeuleFois: 'Affiché une seule fois : ni le code ni le code QR ne seront montrés de nouveau. Ils disparaissent '
    + 'dès que vous touchez « Invitation remise », quittez la fiche ou l’application.',
  consigne: 'La personne lit le code QR avec l’appareil photo de son téléphone, puis entre le code de remise et sa '
    + 'date de naissance sur la page qui s’ouvre.',
  code: 'Code de remise',
  lien: 'Lien d’activation',
  alternativeQr: 'Code QR du lien d’activation, à lire avec l’appareil photo du téléphone de la personne',
  echeance: (le) => `Valable jusqu’au ${le}.`,
  reemise: 'L’invitation précédente est révoquée.',
  remiseFaite: 'Invitation remise',
  retiree: 'Invitation remise : le code et le code QR ne sont plus affichés.',
};

const EN: LibellesDeLaRemise = {
  titre: 'Client portal access',
  explication: 'Hand the person, right here, the invitation to open their portal account: a QR code to scan with '
    + 'their phone and a delivery code. They are shown only once and are not kept anywhere on this device.',
  remettre: 'Hand over the portal invitation in person',
  reemettre: 'Reissue the portal invitation in person',
  avisDeReemission: 'An invitation is already active, or the account is open: reissuing revokes the previous '
    + 'invitation, and activation will replace the password.',
  enCours: 'Issuing the invitation…',
  horsLigne: 'Without a network, the invitation cannot be issued: it is created on the server, and its code must '
    + 'never wait on the device. Try again when the network is back, or hand it over from a workstation.',
  compteSuspendu: 'This person’s portal account is suspended: an invitation does not reopen it. See the '
    + 'establishment’s team.',
  lienRefuse: 'The activation link received does not lead to the platform’s activation page: it is not shown.',
  uneSeuleFois: 'Shown only once: neither the code nor the QR code will be shown again. They disappear as soon as '
    + 'you tap “Invitation handed over”, leave the record or leave the application.',
  consigne: 'The person scans the QR code with their phone’s camera, then enters the delivery code and their date '
    + 'of birth on the page that opens.',
  code: 'Delivery code',
  lien: 'Activation link',
  alternativeQr: 'QR code of the activation link, to scan with the camera of the person’s phone',
  echeance: (le) => `Valid until ${le}.`,
  reemise: 'The previous invitation is revoked.',
  remiseFaite: 'Invitation handed over',
  retiree: 'Invitation handed over: the code and QR code are no longer shown.',
};

const LIBELLES: Readonly<Record<LangueDeLaRemise, LibellesDeLaRemise>> = { 'fr-CA': FR, 'en-CA': EN };

export function libellesDeLaRemise(langue: LangueDeLaRemise): LibellesDeLaRemise {
  return LIBELLES[langue];
}

/** La langue de l'écran d'après celle de l'appareil : l'anglais s'il la demande, le français sinon. */
export function langueDeLaRemise(etiquetteDeLAppareil: string | null | undefined): LangueDeLaRemise {
  return (etiquetteDeLAppareil ?? '').toLowerCase().startsWith('en') ? 'en-CA' : 'fr-CA';
}

/** L'échéance dite à la personne, dans sa langue et au fuseau de l'établissement s'il est connu. */
export function echeanceDite(echeance: string, langue: LangueDeLaRemise, fuseau?: string): string {
  const date = new Date(echeance);
  if (Number.isNaN(date.getTime())) {
    return echeance;
  }
  return new Intl.DateTimeFormat(langue, { dateStyle: 'long', timeStyle: 'short', timeZone: fuseau })
    .format(date);
}
