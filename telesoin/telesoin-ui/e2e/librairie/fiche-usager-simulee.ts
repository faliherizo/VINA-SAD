import { Page, Route } from '@playwright/test';

import referentiels from '../exigences/donnees/referentiels.json' with { type: 'json' };
import portail from '../donnees/portail-de-l-usager.json' with { type: 'json' };

/**
 * Doublure de la fiche usager SAD (lot B1, critères 3.2 à 3.5, ADR-0026) : fiche synthèse, historique,
 * recherche multicritère, consignes de sécurité, milieu de vie (ADR-0172) et heures autorisées CES/AAD (ADR-0174), avec
 * un état propre à la page que les écritures modifient et que les lectures relisent — comme le serveur.
 *
 * <p>Reprend les règles du serveur qui se voient à l'écran : version vérifiée (une saisie périmée est
 * refusée), historique en ajout seul avec valeurs avant et après, consigne retirée une seule fois et
 * toujours lisible. Seul l'usager {@link USAGER_DE_LA_FICHE} a une fiche remplie et des consignes;
 * les autres ont une fiche vide et aucune consigne, pour ne rien changer aux dossiers des autres
 * scénarios.
 */

/** Boucher, Sophie — premier élément de donnees/registre-usagers.json. */
export const USAGER_DE_LA_FICHE = '9629ae7d-c43e-47d5-bb40-74b3af9d01a8';
const AUJOURDHUI = new Date().toISOString().slice(0, 10);

type Valeur = { id: string; code: string; libelleFrancais: string; active: boolean };
const valeurs = referentiels.valeurs as unknown as Record<string, Valeur[]>;

function choix(type: string, code: string) {
  const valeur = valeurs[type].find((v) => v.code === code) as Valeur;
  return { id: valeur.id, code: valeur.code, libelle: valeur.libelleFrancais, active: valeur.active };
}

function parId(id: unknown) {
  for (const [type, liste] of Object.entries(valeurs)) {
    const valeur = liste.find((v) => v.id === id);
    if (valeur) return choix(type, valeur.code);
  }
  return null;
}

interface Changement {
  champ: string;
  libelle: string;
  avant: string | null;
  apres: string | null;
}

const IDENTITE = {
  nam: 'BOUS73062012',
  namFormate: 'BOUS-7306-2012',
  nom: 'Boucher',
  prenom: 'Sophie',
  nomAffichage: 'Boucher, Sophie',
  dateDeNaissance: '1973-06-20',
  telephone: '581-555-0173',
  courriel: null,
  libelleSource: 'Import de fichier',
  creeA: '2026-08-12T14:02:00Z',
  creePar: 'agent.inscription',
  modifieA: '2026-08-12T14:02:00Z',
};

export async function simulerLaFicheUsager(page: Page): Promise<void> {
  let fiche: Record<string, unknown> = {
    usager: USAGER_DE_LA_FICHE,
    identite: IDENTITE,
    version: 1,
    numeroDeDossier: 'D-2026-0173',
    langue: choix('langue', 'FR'),
    preferences: 'Visites en matinée; appeler avant de se présenter.',
    adresses: [
      {
        type: choix('type-d-adresse', 'DOMICILE'),
        adresseCivique: '12, rue de la Mer',
        complement: 'app. 3',
        municipalite: 'Gaspé',
        province: 'QC',
        codePostal: 'G4X 1A1',
        lieuDePrestation: true,
        indications: 'Entrée par l’arrière, sonnette brisée',
      },
    ],
    personnesRessources: [
      {
        nom: 'Julie Boucher',
        lien: choix('lien-avec-l-usager', 'ENFANT'),
        role: choix('role-de-personne-ressource', 'PERSONNE_A_JOINDRE'),
        telephone: '418-555-0101',
        courriel: null,
      },
    ],
    identifiantsSources: [{ systeme: choix('systeme-source', 'ICLSC'), valeur: 'ICLSC-0173' }],
  };
  const versions: { numero: number; auteur: string; survenueA: string; changements: Changement[] }[] = [
    {
      numero: 1,
      auteur: 'agent.inscription',
      survenueA: '2026-08-12T14:05:00Z',
      changements: [
        { champ: 'numeroDeDossier', libelle: 'Numéro de dossier', avant: null, apres: 'D-2026-0173' },
        { champ: 'langue', libelle: 'Langue', avant: null, apres: 'Français' },
      ],
    },
  ];
  const consignes: Record<string, unknown>[] = [
    {
      identifiant: 'c0000001-0000-4000-8000-000000000001',
      usager: USAGER_DE_LA_FICHE,
      categorie: choix('categorie-de-consigne-de-securite', 'INTERVENTION_A_DEUX'),
      texte: 'Chien non attaché à l’arrivée : visite à deux, appeler avant d’entrer.',
      debut: '2026-11-01',
      fin: null,
      auteur: 'inf.tremblay',
      consigneeA: '2026-11-01T13:00:00Z',
      enVigueur: true,
      retiree: false,
    },
  ];
  const corps = (route: Route) => (route.request().postDataJSON() ?? {}) as Record<string, unknown>;
  const usagerDe = (route: Route) => decodeURIComponent(new URL(route.request().url()).pathname.split('/')[3] ?? '');
  const ficheDe = (usager: string) =>
    usager === USAGER_DE_LA_FICHE
      ? fiche
      : { usager, identite: { ...IDENTITE, nomAffichage: 'Usager sans fiche' }, version: 0, adresses: [], personnesRessources: [], identifiantsSources: [] };

  await page.route('**/api/registre-usagers/recherche**', async (route) => {
    // US-635 : l'usagère de la fiche est suggérée dès trois caractères de son nom; les autres saisies passent à la
    // doublure des suggestions tirée de la cohorte, dans `api-simulee.ts`.
    if (new URL(route.request().url()).pathname.endsWith('/suggestions')) {
      const saisie = (new URL(route.request().url()).searchParams.get('saisie') ?? '').trim().toLowerCase();
      if (saisie.length < 3 || !'boucher, sophie'.includes(saisie)) {
        await route.fallback();
        return;
      }
      await route.fulfill({ json: [{ identifiant: USAGER_DE_LA_FICHE, nomAffichage: 'Boucher, Sophie', namFormate: 'BOUS-7306-2012',
        dateDeNaissance: '1973-06-20', numeroDeDossier: fiche['numeroDeDossier'], adresse: '12, rue de la Mer, Gaspé' }] });
      return;
    }
    const criteres = new URL(route.request().url()).searchParams;
    const trouve = ['nom', 'prenom', 'numeroDeDossier', 'adresse', 'identifiantSource', 'nam', 'dateDeNaissance']
      .some((cle) => criteres.has(cle));
    const elements = trouve && !criteres.get('nom')?.toLowerCase().startsWith('zz')
      ? [{ identifiant: USAGER_DE_LA_FICHE, nomAffichage: 'Boucher, Sophie', namFormate: 'BOUS-7306-2012', dateDeNaissance: '1973-06-20', numeroDeDossier: fiche['numeroDeDossier'], adresse: '12, rue de la Mer, Gaspé' }]
      : [];
    await route.fulfill({ json: { elements, numeroPage: 0, taillePage: 25, total: elements.length } });
  });

  await page.route('**/api/registre-usagers/*/fiche', async (route) => {
    const usager = usagerDe(route);
    if (route.request().method() !== 'PUT') {
      await route.fulfill({ json: ficheDe(usager) });
      return;
    }
    const saisie = corps(route);
    if (saisie['version'] !== fiche['version']) {
      await route.fulfill({ status: 422, json: { detail: 'La fiche a été modifiée par quelqu’un d’autre depuis son ouverture : rechargez-la avant d’enregistrer.' } });
      return;
    }
    const adresses: Record<string, unknown>[] = (saisie['adresses'] as Record<string, unknown>[]).map((a) => ({ ...a, type: parId(a['type']) }));
    const avant = (fiche['adresses'] as Record<string, unknown>[]).map((a) => `${a['adresseCivique']}, ${a['municipalite']}`).join('\n');
    const apres = adresses.map((a) => `${a['adresseCivique']}, ${a['municipalite']}`).join('\n');
    fiche = {
      ...fiche,
      version: Number(fiche['version']) + 1,
      numeroDeDossier: saisie['numeroDeDossier'],
      langue: parId(saisie['langue']),
      preferences: saisie['preferences'],
      adresses,
      personnesRessources: (saisie['personnesRessources'] as Record<string, unknown>[]).map((p) => ({ ...p, lien: parId(p['lien']), role: parId(p['role']) })),
      identifiantsSources: (saisie['identifiantsSources'] as Record<string, unknown>[]).map((i) => ({ ...i, systeme: parId(i['systeme']) })),
    };
    if (avant !== apres) {
      versions.unshift({ numero: versions.length + 1, auteur: 'inf.tremblay', survenueA: new Date().toISOString(), changements: [{ champ: 'adresses', libelle: 'Adresses', avant, apres }] });
    }
    await route.fulfill({ json: fiche });
  });

  // Q-E05-2 (US-570) : le NAM entier, sur demande; le serveur consigne le geste, la doublure le rend.
  await page.route('**/api/registre-usagers/*/fiche/affichage-du-nam', async (route) => {
    const identite = (ficheDe(usagerDe(route))['identite'] ?? IDENTITE) as unknown as typeof IDENTITE;
    await route.fulfill({ json: { nam: identite.nam, namFormate: identite.namFormate } });
  });

  await page.route('**/api/registre-usagers/*/fiche/historique', async (route) => {
    await route.fulfill({ json: usagerDe(route) === USAGER_DE_LA_FICHE ? versions : [] });
  });

  await page.route('**/api/registre-usagers/*/consignes-de-securite**', async (route) => {
    const usager = usagerDe(route);
    const chemin = new URL(route.request().url()).pathname;
    if (chemin.endsWith('/retrait')) {
      const identifiant = decodeURIComponent(chemin.split('/').at(-2) ?? '');
      const consigne = consignes.find((c) => c['identifiant'] === identifiant);
      if (!consigne || consigne['retiree']) {
        await route.fulfill({ status: 422, json: { detail: 'Cette consigne est déjà retirée.' } });
        return;
      }
      Object.assign(consigne, { retiree: true, enVigueur: false, retireePar: 'inf.tremblay', retireeA: new Date().toISOString(), motifDeRetrait: corps(route)['motif'] });
      await route.fulfill({ status: 204 });
      return;
    }
    if (route.request().method() === 'POST') {
      const saisie = corps(route);
      const nouvelle = {
        identifiant: `c0000001-0000-4000-8000-00000000000${consignes.length + 1}`,
        usager,
        categorie: parId(saisie['categorie']),
        texte: saisie['texte'],
        debut: saisie['debut'],
        fin: saisie['fin'],
        auteur: 'inf.tremblay',
        consigneeA: new Date().toISOString(),
        enVigueur: String(saisie['debut']) <= AUJOURDHUI,
        retiree: false,
      };
      consignes.unshift(nouvelle);
      await route.fulfill({ status: 201, json: nouvelle });
      return;
    }
    const toutes = new URL(route.request().url()).searchParams.get('toutes') === 'true';
    const siennes = consignes.filter((c) => c['usager'] === usager);
    await route.fulfill({ json: toutes ? siennes : siennes.filter((c) => c['enVigueur']) });
  });

  await simulerLeMilieuDeVie(page);
  await simulerLesHeuresAutorisees(page);
  await simulerLePortailDeLUsager(page);
}

/** La RPA du répertoire des partenaires que la doublure propose (ADR-0172). */
export const RESSOURCE_DES_PINS = { identifiant: 'b5580000-0000-4000-8000-000000000001', nom: 'Résidence des Pins',
  adresse: '300, boulevard de Gaspé, Gaspé' };

interface DeclarationSimulee {
  identifiant: string;
  type: ReturnType<typeof choix>;
  ressource: typeof RESSOURCE_DES_PINS | null;
  precision: string | null;
  adresse: string;
  depuis: string;
  declarePar: string;
  declareLe: string;
}

/**
 * Le milieu de vie au dossier (addenda 1, Q15; ADR-0172), selon les règles du serveur qui se voient à l'écran : chaque
 * milieu vaut depuis son jour jusqu'à la veille du suivant; une déclaration du même jour remplace la précédente sans
 * l'effacer; sans adresse saisie, le milieu prend celle de la ressource; sans adresse du tout, refus en clair.
 */
async function simulerLeMilieuDeVie(page: Page): Promise<void> {
  const declarations: DeclarationSimulee[] = [{
    identifiant: 'b5580000-0000-4000-8000-000000000101', type: choix('milieu-de-vie', 'DOMICILE'), ressource: null,
    precision: null, adresse: '12, rue de la Mer, Gaspé', depuis: '2026-01-05', declarePar: 'agent.inscription',
    declareLe: '2026-01-05T14:00:00Z',
  }];

  const veille = (jour: string) => {
    const date = new Date(`${jour}T12:00:00Z`);
    date.setUTCDate(date.getUTCDate() - 1);
    return date.toISOString().slice(0, 10);
  };

  const vue = () => {
    const ordre = [...declarations].sort((a, b) => a.depuis.localeCompare(b.depuis) || a.declareLe.localeCompare(b.declareLe));
    const periodes = ordre.map((declaration, rang) => {
      const suivante = ordre[rang + 1];
      const remplacee = suivante?.depuis === declaration.depuis;
      const jusquAu = !remplacee && suivante ? veille(suivante.depuis) : null;
      const enVigueur = !remplacee && declaration.depuis <= AUJOURDHUI && (!jusquAu || AUJOURDHUI <= jusquAu);
      const milieu = [declaration.type.libelle, [declaration.ressource?.nom, declaration.precision].filter(Boolean).join(', ')]
        .filter(Boolean).join(' — ');
      return { ...declaration, milieu, jusquAu, enVigueur, remplacee };
    }).reverse();
    return { usager: USAGER_DE_LA_FICHE, enVigueur: periodes.find((periode) => periode.enVigueur), periodes,
      ressources: [RESSOURCE_DES_PINS] };
  };

  await page.route('**/api/registre-usagers/*/milieux-de-vie', async (route) => {
    const usager = decodeURIComponent(new URL(route.request().url()).pathname.split('/')[3] ?? '');
    if (usager !== USAGER_DE_LA_FICHE) {
      await route.fulfill({ json: { usager, periodes: [], ressources: [RESSOURCE_DES_PINS] } });
      return;
    }
    if (route.request().method() !== 'POST') {
      await route.fulfill({ json: vue() });
      return;
    }
    const saisie = (route.request().postDataJSON() ?? {}) as Record<string, string | null>;
    const ressource = saisie['ressource'] === RESSOURCE_DES_PINS.identifiant ? RESSOURCE_DES_PINS : null;
    const adresse = saisie['adresse'] ?? ressource?.adresse ?? null;
    if (!adresse) {
      await route.fulfill({ status: 422, json: { detail: "Un milieu de vie a une adresse : celle où l'on intervient." } });
      return;
    }
    const type = valeurs['milieu-de-vie'].find((valeur) => valeur.id === saisie['type']) as Valeur;
    declarations.push({ identifiant: `b5580000-0000-4000-8000-00000000010${declarations.length + 1}`,
      type: choix('milieu-de-vie', type.code), ressource, precision: saisie['precision'] ?? null, adresse,
      depuis: String(saisie['depuis']), declarePar: 'inf.tremblay', declareLe: new Date().toISOString() });
    await route.fulfill({ status: 201, json: vue() });
  });
}

interface AutorisationSimulee {
  identifiant: string;
  heures: number;
  periodicite: 'SEMAINE' | 'MOIS';
  service: ReturnType<typeof choix>;
  besoins: string | null;
  du: string;
  au: string | null;
  decideeLe: string;
  reference: string | null;
  remplace: string | null;
  inscritePar: string;
  inscriteLe: string;
}

/**
 * Les heures autorisées en allocation directe (CES/AAD) au dossier (addenda 1, Q27; ADR-0174), selon les règles du
 * serveur qui se voient à l'écran : pas plus d'heures que la période n'en compte; une décision nouvelle remplace une
 * autorisation, qui reste à l'historique; une autorisation ne se remplace qu'une fois. Aucune heure effectuée.
 */
async function simulerLesHeuresAutorisees(page: Page): Promise<void> {
  const autorisations: AutorisationSimulee[] = [{
    identifiant: 'b5590000-0000-4000-8000-000000000101', heures: 10, periodicite: 'SEMAINE',
    service: choix('service-offert', 'AIDE_A_DOMICILE'), besoins: 'Aide au bain', du: '2026-09-01', au: null,
    decideeLe: '2026-08-25', reference: 'D-2026-090', remplace: null, inscritePar: 'agent.inscription',
    inscriteLe: '2026-08-26T14:00:00Z',
  }];
  const plafonds = { SEMAINE: 168, MOIS: 744 };

  const etat = (autorisation: AutorisationSimulee) => {
    if (autorisations.some((autre) => autre.remplace === autorisation.identifiant)) return 'REMPLACEE';
    if (AUJOURDHUI < autorisation.du) return 'A_VENIR';
    return autorisation.au && autorisation.au < AUJOURDHUI ? 'ECHUE' : 'EN_VIGUEUR';
  };

  const vue = () => {
    const historique = [...autorisations]
      .sort((a, b) => b.du.localeCompare(a.du) || b.inscriteLe.localeCompare(a.inscriteLe))
      .map((autorisation) => ({ ...autorisation, etat: etat(autorisation),
        remplaceePar: autorisations.find((autre) => autre.remplace === autorisation.identifiant)?.identifiant ?? null }));
    return { usager: USAGER_DE_LA_FICHE, enVigueur: historique.filter((une) => une.etat === 'EN_VIGUEUR'), historique };
  };

  await page.route('**/api/registre-usagers/*/heures-autorisees', async (route) => {
    const usager = decodeURIComponent(new URL(route.request().url()).pathname.split('/')[3] ?? '');
    if (usager !== USAGER_DE_LA_FICHE) {
      await route.fulfill({ json: { usager, enVigueur: [], historique: [] } });
      return;
    }
    if (route.request().method() !== 'POST') {
      await route.fulfill({ json: vue() });
      return;
    }
    const saisie = (route.request().postDataJSON() ?? {}) as Record<string, string | null>;
    const periodicite = saisie['periodicite'] === 'MOIS' ? 'MOIS' : 'SEMAINE';
    const heures = Number(saisie['heures']);
    if (heures > plafonds[periodicite]) {
      await route.fulfill({ status: 422, json: { detail: "On n'autorise pas plus d'heures que la période n'en compte." } });
      return;
    }
    if (saisie['remplace'] && autorisations.some((autre) => autre.remplace === saisie['remplace'])) {
      await route.fulfill({ status: 422,
        json: { detail: 'Cette autorisation est déjà remplacée : remplacez la plus récente.' } });
      return;
    }
    const service = valeurs['service-offert'].find((valeur) => valeur.id === saisie['service']) as Valeur;
    autorisations.push({ identifiant: `b5590000-0000-4000-8000-00000000010${autorisations.length + 2}`, heures,
      periodicite, service: choix('service-offert', service.code), besoins: saisie['besoins'] ?? null,
      du: String(saisie['du']), au: saisie['au'] ?? null, decideeLe: String(saisie['decideeLe']),
      reference: saisie['reference'] ?? null, remplace: saisie['remplace'] ?? null, inscritePar: 'inf.tremblay',
      inscriteLe: new Date().toISOString() });
    await route.fulfill({ status: 201, json: vue() });
  });
}

interface InvitationSimulee {
  identifiant: string;
  nature: 'USAGER' | 'PROCHE';
  etat: 'ACTIVE' | 'ECHUE' | 'REVOQUEE' | 'CONSOMMEE';
  emiseA: string;
  echeance: string;
  emisePar: string;
  revoqueeA: string | null;
  nomDuProche: string | null;
}

/**
 * L'accès au portail à la fiche (US-642, ADR-0244 — `donnees/portail-de-l-usager.json`), selon les règles du serveur
 * qui se voient à l'écran : une seule invitation active de l'usager; le code de remise rendu une fois, à l'émission;
 * un proche lié par le consentement de l'usager, délié par sa révocation; les comptes de proche proposés dès trois
 * lettres. Seule la fiche {@link USAGER_DE_LA_FICHE} a des proches liés.
 */
async function simulerLePortailDeLUsager(page: Page): Promise<void> {
  const invitations: InvitationSimulee[] = [];
  let proches = [...portail.prochesLies];
  const refus = (detail: string) => ({ status: 422, contentType: 'application/problem+json',
    json: { title: 'Règle métier', status: 422, detail } });
  const vue = (usager: string) => ({
    invitationDeLUsager: invitations.filter((une) => une.nature === 'USAGER').at(-1) ?? null,
    invitationsDeProches: invitations.filter((une) => une.nature === 'PROCHE').reverse(),
    prochesLies: usager === USAGER_DE_LA_FICHE ? proches : [],
  });

  await page.route('**/api/registre-usagers/proches-connus**', async (route) => {
    const saisie = (new URL(route.request().url()).searchParams.get('saisie') ?? '').toLowerCase();
    await route.fulfill({ json: saisie.length < 3 ? [] : portail.prochesConnus
      .filter((proche) => `${proche.nom} ${proche.identifiant}`.toLowerCase().includes(saisie)) });
  });

  await page.route('**/api/registre-usagers/*/portail', async (route) => {
    await route.fulfill({ json: vue(decodeURIComponent(new URL(route.request().url()).pathname.split('/')[3] ?? '')) });
  });

  await page.route('**/api/registre-usagers/*/portail/invitations', async (route) => {
    const corps = (route.request().postDataJSON() ?? {}) as Record<string, string>;
    const nature = corps['nature'] === 'PROCHE' ? 'PROCHE' : 'USAGER';
    const lien = corps['canalDuLien'] ?? 'EN_PERSONNE';
    const code = corps['canalDuCode'] ?? 'EN_PERSONNE';
    if (nature === 'USAGER' && invitations.some((une) => une.nature === 'USAGER' && une.etat === 'ACTIVE')) {
      await route.fulfill(refus(portail.refusDejaActive));
      return;
    }
    // US-644 : la démonstration n'a pas de fournisseur de textos; le serveur refuse avant d'émettre quoi que ce soit.
    if (lien === 'TEXTO' || code === 'TEXTO') {
      await route.fulfill(refus(portail.refusTextoIndisponible));
      return;
    }
    const emiseA = new Date();
    const invitation: InvitationSimulee = { identifiant: `16420000-0000-4000-8000-00000000000${invitations.length + 1}`,
      nature, etat: 'ACTIVE', emiseA: emiseA.toISOString(),
      echeance: new Date(emiseA.getTime() + portail.dureeEnHeures * 3_600_000).toISOString(), emisePar: portail.emisePar,
      revoqueeA: null, nomDuProche: nature === 'PROCHE' ? corps['nomDuProche'] : null };
    invitations.push(invitation);
    await route.fulfill({ status: 201, json: { invitation, codeDeRemise: portail.codeDeRemise,
      lienDActivation: lien === 'COURRIEL' ? null : portail.lienDActivation, remise: { lien, code } } });
  });

  await page.route('**/api/registre-usagers/*/portail/invitations/*/revocation', async (route) => {
    const identifiant = new URL(route.request().url()).pathname.split('/').at(-2);
    const invitation = invitations.find((une) => une.identifiant === identifiant);
    if (invitation) {
      invitation.etat = 'REVOQUEE';
      invitation.revoqueeA = new Date().toISOString();
    }
    await route.fulfill({ status: 204 });
  });

  await page.route('**/api/registre-usagers/*/portail/proches**', async (route) => {
    if (route.request().method() === 'DELETE') {
      const consentement = new URL(route.request().url()).pathname.split('/').at(-1);
      proches = proches.filter((proche) => proche.consentement !== consentement);
      await route.fulfill({ status: 204 });
      return;
    }
    const corps = (route.request().postDataJSON() ?? {}) as Record<string, string | boolean>;
    const compte = portail.prochesConnus.find((proche) => proche.identifiant === corps['identifiant']);
    const consentement = `c6420000-0000-4000-8000-00000000010${proches.length}`;
    proches = [...proches, { consentement, identifiant: String(corps['identifiant']), nom: compte?.nom ?? '',
      consultation: corps['consultation'] === true, saisie: corps['saisie'] === true,
      notifications: corps['notifications'] === true, accordeA: new Date().toISOString() }];
    await route.fulfill({ status: 201, json: { consentement } });
  });
}
