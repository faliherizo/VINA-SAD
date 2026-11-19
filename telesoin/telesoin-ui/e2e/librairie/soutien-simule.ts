import { Page, Route } from '@playwright/test';

/**
 * Doublure de l'accès de soutien encadré (lot TI 12, critère 16.7, ADR-0037) : une demande en attente
 * faite par un autre membre du soutien, un historique propre à la page que les gestes allongent, et
 * aucun accès en cours au départ — le bandeau n'apparaît qu'après une approbation, comme sur le serveur.
 *
 * <p>Les règles sont celles du domaine : rien n'est lisible avant l'approbation; on accorde de 1 h à la
 * durée demandée; un refus et une révocation se motivent; une demande ne se décide qu'une fois; seul le
 * demandeur lit sous l'accès, dans sa portée; la durée demandée ne dépasse pas le plafond (8 h).
 */

type Portee = 'CONFIGURATION' | 'JOURNAL';

interface Acces {
  identifiant: string;
  etablissement: string;
  demandeur: string;
  motif: string;
  referenceDuBillet: string;
  portees: { code: Portee; libelle: string }[];
  heuresDemandees: number;
  demandeLe: string;
  situation: 'EN_ATTENTE' | 'EN_COURS' | 'REFUSE' | 'REVOQUE' | 'EXPIRE';
  situationEnClair: string;
  debut: string | null;
  fin: string | null;
  echeanceLocale: string | null;
  fuseau: string;
  decisions: { nature: string; par: string; motif: string | null; le: string }[];
}

const LIBELLES: Record<Portee, string> = {
  CONFIGURATION: 'Lecture des paramètres en vigueur de l’établissement',
  JOURNAL: 'Lecture du journal d’utilisation de l’établissement, sans l’usager concerné',
};
const EN_CLAIR = { EN_ATTENTE: 'En attente', EN_COURS: 'En cours', REFUSE: 'Refusé', REVOQUE: 'Révoqué', EXPIRE: 'Expiré' };
const ETABLISSEMENTS = ['SQ-CN', 'SQ-EST', 'SQ-AT'];
const PLAFOND = 8;
const MAINTENANT = '2026-11-19T15:00:00Z';

async function probleme(route: Route, status: number, detail: string): Promise<void> {
  await route.fulfill({ status, contentType: 'application/problem+json', json: { status, title: 'Refus', detail } });
}

/** L'échéance à l'heure de l'établissement (America/Toronto, UTC−5 en novembre), comme la rend le serveur. */
function echeanceLocale(fin: Date): string {
  return new Date(fin.getTime() - 5 * 3_600_000).toISOString().slice(0, 19);
}

export async function simulerLeSoutien(page: Page): Promise<void> {
  const acces: Acces[] = [
    {
      identifiant: '00000083-0000-4000-8000-000000000001', etablissement: 'SQ-CN', demandeur: 'soutien.diane',
      motif: 'Les rappels de mesures ne partent plus depuis lundi', referenceDuBillet: 'BIL-2026-311',
      portees: [{ code: 'CONFIGURATION', libelle: LIBELLES.CONFIGURATION }], heuresDemandees: 4,
      demandeLe: '2026-11-19T13:40:00Z', situation: 'EN_ATTENTE', situationEnClair: EN_CLAIR.EN_ATTENTE,
      debut: null, fin: null, echeanceLocale: null, fuseau: 'America/Toronto', decisions: [],
    },
    {
      // Approuvé par un autre établissement : l'exploitation y lit; la Capitale-Nationale ne le voit pas.
      identifiant: '00000083-0000-4000-8000-000000000002', etablissement: 'SQ-EST', demandeur: 'exploitation',
      motif: 'Vérifier le fuseau horaire après la mise en service', referenceDuBillet: 'BIL-2026-298',
      portees: [{ code: 'CONFIGURATION', libelle: LIBELLES.CONFIGURATION }, { code: 'JOURNAL', libelle: LIBELLES.JOURNAL }],
      heuresDemandees: 2, demandeLe: '2026-11-19T14:30:00Z', situation: 'EN_COURS', situationEnClair: EN_CLAIR.EN_COURS,
      debut: '2026-11-19T14:45:00Z', fin: '2026-11-19T16:45:00Z', echeanceLocale: '2026-11-19T11:45:00',
      fuseau: 'America/Toronto', decisions: [{ nature: 'APPROBATION', par: 'admin.estrie', motif: null, le: '2026-11-19T14:45:00Z' }],
    },
  ];
  const actes = new Map<string, { identifiant: string; portee: Portee; libelle: string; auteur: string; survenuLe: string }[]>();
  let compteur = 2;

  const trouver = (identifiant: string) => acces.find((un) => un.identifiant === identifiant);
  const decider = (un: Acces, nature: string, par: string, motif: string | null) => {
    un.decisions.push({ nature, par, motif, le: MAINTENANT });
  };

  await page.route('**/api/administration/soutien/acces**', async (route) => {
    const url = new URL(route.request().url());
    const [, identifiant, geste] = url.pathname.match(/\/soutien\/acces(?:\/([^/]+))?(?:\/([^/]+))?$/) ?? [];
    if (identifiant === 'en-cours') {
      await route.fulfill({ json: acces.filter((un) => un.etablissement === 'SQ-CN' && un.situation === 'EN_COURS') });
      return;
    }
    if (!identifiant) {
      await route.fulfill({ json: acces.filter((un) => un.etablissement === 'SQ-CN') });
      return;
    }
    const vise = trouver(decodeURIComponent(identifiant));
    if (!vise || vise.etablissement !== 'SQ-CN') {
      await probleme(route, 404, 'Aucun accès de soutien sous cet identifiant pour cet établissement.');
      return;
    }
    if (geste === 'actes') {
      await route.fulfill({ json: actes.get(vise.identifiant) ?? [] });
      return;
    }
    const corps = (route.request().postDataJSON() ?? {}) as { heures?: number | null; motif?: string };
    if (geste === 'approbation') {
      const heures = corps.heures ?? vise.heuresDemandees;
      if (vise.situation !== 'EN_ATTENTE') {
        await probleme(route, 422, 'Cette demande d’accès de soutien est déjà décidée.');
        return;
      }
      if (heures < 1 || heures > vise.heuresDemandees) {
        await probleme(route, 422, `L’établissement accorde de 1 à ${vise.heuresDemandees} h, la durée demandée.`);
        return;
      }
      const fin = new Date(Date.parse(MAINTENANT) + heures * 3_600_000);
      decider(vise, 'APPROBATION', 'admin.capitale', null);
      Object.assign(vise, {
        situation: 'EN_COURS', situationEnClair: EN_CLAIR.EN_COURS, debut: MAINTENANT, fin: fin.toISOString(),
        echeanceLocale: echeanceLocale(fin),
      });
      await route.fulfill({ json: vise });
      return;
    }
    if (!corps.motif?.trim()) {
      await probleme(route, 400, 'Un refus ou une révocation se motive.');
      return;
    }
    const attendue = geste === 'refus' ? 'EN_ATTENTE' : 'EN_COURS';
    if (vise.situation !== attendue) {
      await probleme(route, 422, geste === 'refus' ? 'Cette demande d’accès de soutien est déjà décidée.' : 'Seul un accès en cours se révoque.');
      return;
    }
    decider(vise, geste === 'refus' ? 'REFUS' : 'REVOCATION', 'admin.capitale', corps.motif.trim());
    Object.assign(vise, geste === 'refus'
      ? { situation: 'REFUSE', situationEnClair: EN_CLAIR.REFUSE }
      : { situation: 'REVOQUE', situationEnClair: EN_CLAIR.REVOQUE, fin: MAINTENANT, echeanceLocale: echeanceLocale(new Date(MAINTENANT)) });
    await route.fulfill({ json: vise });
  });

  await page.route('**/api/exploitation/soutien', async (route) => {
    await route.fulfill({ json: acces });
  });

  await page.route('**/api/exploitation/etablissements/*/soutien**', async (route) => {
    const url = new URL(route.request().url());
    const [, code, identifiant, lecture] =
      url.pathname.match(/\/etablissements\/([^/]+)\/soutien(?:\/([^/]+))?(?:\/([^/]+))?$/) ?? [];
    const etablissement = decodeURIComponent(code ?? '');
    if (!identifiant) {
      const corps = route.request().postDataJSON() as { motif: string; referenceDuBillet: string; portees: Portee[]; heures: number };
      if (!ETABLISSEMENTS.includes(etablissement)) {
        await probleme(route, 404, `Aucun établissement inscrit sous le code « ${etablissement} ».`);
        return;
      }
      if (corps.heures > PLAFOND) {
        await probleme(route, 422, `La durée demandée (${corps.heures} h) dépasse le plafond fixé par l’établissement (${PLAFOND} h).`);
        return;
      }
      const nouveau: Acces = {
        identifiant: `00000083-0000-4000-8000-${String(++compteur).padStart(12, '0')}`, etablissement,
        demandeur: 'exploitation', motif: corps.motif, referenceDuBillet: corps.referenceDuBillet,
        portees: corps.portees.map((portee) => ({ code: portee, libelle: LIBELLES[portee] })), heuresDemandees: corps.heures,
        demandeLe: MAINTENANT, situation: 'EN_ATTENTE', situationEnClair: EN_CLAIR.EN_ATTENTE, debut: null, fin: null,
        echeanceLocale: null, fuseau: 'America/Toronto', decisions: [],
      };
      acces.unshift(nouveau);
      await route.fulfill({ status: 201, json: nouveau });
      return;
    }
    const vise = trouver(decodeURIComponent(identifiant));
    if (!vise || vise.etablissement !== etablissement) {
      await probleme(route, 404, 'Aucun accès de soutien sous cet identifiant pour cet établissement.');
      return;
    }
    const portee: Portee = lecture === 'journal' ? 'JOURNAL' : 'CONFIGURATION';
    if (vise.situation !== 'EN_COURS' || vise.demandeur !== 'exploitation'
        || !vise.portees.some((couverte) => couverte.code === portee)) {
      await probleme(route, 403, `L’accès de soutien n’est pas en cours : ${vise.situationEnClair}.`);
      return;
    }
    const faits = actes.get(vise.identifiant) ?? [];
    faits.unshift({ identifiant: `acte-${faits.length + 1}`, portee, libelle: LIBELLES[portee], auteur: 'exploitation', survenuLe: MAINTENANT });
    actes.set(vise.identifiant, faits);
    if (portee === 'CONFIGURATION') {
      await route.fulfill({ json: [
        { module: 'plateforme', valeurs: { fuseauHoraire: 'America/Toronto', journalPeriodeParDefautJours: '7', soutienDureeMaximaleHeures: '8' } },
      ] });
      return;
    }
    await route.fulfill({ json: {
      elements: [
        { survenuA: '2026-11-19T14:12:00Z', auteur: 'inf.tremblay', roles: ['ROLE_TS_INTERVENANT'], acte: 'CONSULTER_DOSSIER', libelleActe: 'Consultation du dossier d’un usager', reussi: true, dureeMillisecondes: 41 },
        { survenuA: '2026-11-19T14:20:00Z', auteur: 'pilote.clinique', roles: ['ROLE_TS_PILOTAGE'], acte: 'FIXER_UN_PARAMETRE', libelleActe: 'Paramètre fixé', reussi: false, dureeMillisecondes: 12 },
      ],
      numeroPage: 0, taillePage: 25, total: 2,
    } });
  });
}
