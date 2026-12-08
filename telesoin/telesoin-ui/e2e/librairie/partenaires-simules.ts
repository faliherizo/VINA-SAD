import { Page, Route } from '@playwright/test';

import { identiteDuScenario } from './connexion';
import { SOINS_INFIRMIERS } from './demandes-simulees';
import { VISITE } from './services-rendus-simules';

/**
 * Doublure des partenaires, du portail et des mandats (lot I, critères 2.4 et 8.1 à 8.6, ADR-0047), avec un état
 * propre à la page que les écritures modifient et que les lectures relisent — comme le serveur.
 *
 * <p>Reprend les règles du serveur qui se voient à l'écran : une fiche nomme son partenaire, son type, un
 * territoire, un service, un responsable et un moyen de le joindre; une suspension est motivée; une entente couvre
 * au moins un service; un retrait de compte, un refus, une fin de mandat et une prise en charge sont motivés; un
 * mandat terminé ne reçoit plus rien. Le portail ne s'ouvre qu'au compte partenaire.
 */

/** Les fonctions du portail qu'un type ouvre toutes (critère 8.3, ADR-0141). */
export const TOUTES_LES_FONCTIONS: readonly string[] = ['ORIENTATIONS', 'MESSAGES', 'SIGNALEMENTS',
  'CONFIRMATION_DES_SERVICES', 'SERVICES_DECLARES', 'DISPONIBILITES', 'PIECES_PARTAGEES', 'DEPOT_DE_PIECES',
  'PLANS_PARTAGES'];
export const EESAD = 'p0000001-0000-4000-8000-000000000001';
export const PHARE = 'p0000001-0000-4000-8000-000000000002';
export const ORIENTATION_RECUE = 'o0000009-0000-4000-8000-000000000001';
export const MANDAT_EN_COURS = 'm0000001-0000-4000-8000-000000000001';
export const SIGNALEMENT_A_PRENDRE = 's0000001-0000-4000-8000-000000000001';

type Choix = { identifiant: string; libelle: string };

const TYPES = [
  { id: 'a7000000-0000-4000-8000-000000000001', code: 'EESAD', libelle: 'Entreprise d’économie sociale en aide à domicile (EÉSAD)', active: true },
  { id: 'a7000000-0000-4000-8000-000000000002', code: 'RPA', libelle: 'Résidence privée pour aînés (RPA)', active: true },
];
const NATURES: Choix[] = [
  { identifiant: 'a7100000-0000-4000-8000-000000000001', libelle: 'Écart de service' },
  { identifiant: 'a7100000-0000-4000-8000-000000000002', libelle: 'Événement nécessitant un suivi' },
];
const SOINS: Choix = { identifiant: SOINS_INFIRMIERS, libelle: 'Soins infirmiers' };
const GASPE: Choix = { identifiant: 'GASPE', libelle: 'RLS de La Côte-de-Gaspé' };
const MAINTENANT = '2026-11-20T15:00:00Z';

function probleme(route: Route, statut: number, detail: string) {
  return route.fulfill({ status: statut, contentType: 'application/problem+json', json: { status: statut, detail } });
}

function fiche(nom: string, type: (typeof TYPES)[number], statut: 'ACTIF' | 'SUSPENDU', motif: string | null) {
  return {
    nom, type: { identifiant: type.id, libelle: type.libelle }, adresse: '12, rue de la Mer, Gaspé',
    telephone: '418-555-0101', courriel: 'accueil@eesad.ca', territoires: [GASPE], services: [SOINS], capacite: 10,
    responsables: [{ nom: 'Julie Cyr', fonction: 'Directrice', telephone: '418-555-0102', courriel: null }],
    statut, libelleStatut: statut === 'ACTIF' ? 'Actif' : 'Suspendu', motif,
  };
}

/** Les fonctions que le type du partenaire ouvre, par page : toutes, sauf si un scénario les restreint. */
const FONCTIONS_DU_PORTAIL = new WeakMap<Page, readonly string[]>();

/** Restreint les fonctions du portail simulé, comme le ferait une règle du type (ADR-0141). */
export function restreindreLePortail(page: Page, fonctions: readonly string[]): void {
  FONCTIONS_DU_PORTAIL.set(page, fonctions);
}

export async function simulerLesPartenaires(page: Page): Promise<void> {
  const estPartenaire = () => (identiteDuScenario()?.roles ?? []).includes('ROLE_TS_PARTENAIRE');
  const moi = () => identiteDuScenario()?.identifiant ?? 'inf.tremblay';
  const corps = (route: Route) => (route.request().postDataJSON() ?? {}) as Record<string, unknown>;

  const partenaires = [
    {
      identifiant: EESAD, versions: [{ numero: 1, auteur: 'pilote.clinique', inscriteLe: MAINTENANT,
        fiche: fiche('EÉSAD de la Côte', TYPES[0], 'ACTIF', null) }],
      ententes: [{ identifiant: 'n0000001-0000-4000-8000-000000000001', reference: 'C-2027-01', services: [SOINS],
        debut: '2026-01-01', fin: '2027-12-31', enVigueur: true, inscritePar: 'pilote.clinique', inscriteLe: MAINTENANT }],
      comptes: [{ identifiant: 'c0000001-0000-4000-8000-000000000001', compte: 'eesad.julie', rattachePar: 'admin.capitale',
        rattacheLe: MAINTENANT, actif: true, retirePar: null as string | null, retireLe: null as string | null,
        motifDuRetrait: null as string | null }],
    },
    {
      identifiant: PHARE, versions: [{ numero: 1, auteur: 'pilote.clinique', inscriteLe: MAINTENANT,
        fiche: fiche('Résidence du Phare', TYPES[1], 'SUSPENDU', 'Vérification annuelle') }],
      ententes: [] as Record<string, unknown>[], comptes: [] as Record<string, unknown>[],
    },
  ];
  const mandats = [{
    identifiant: MANDAT_EN_COURS, partenaire: { identifiant: EESAD, libelle: 'EÉSAD de la Côte' },
    nomUsager: 'Tremblay, Louise', demande: 'd0000001-0000-4000-8000-000000000002', objet: 'Aide au bain deux fois par semaine',
    service: SOINS, equipe: { identifiant: 'e1', libelle: 'Soutien à domicile Nord' }, acceptePar: 'eesad.julie',
    confieLe: MAINTENANT, echeance: '2026-11-24T15:00:00Z', enCours: true, terminePar: null as string | null,
    termineLe: null as string | null, motifDeFin: null as string | null, partageAdmis: true,
    messages: [{ auteur: 'eesad.julie', cote: 'PARTENAIRE', ecritLe: MAINTENANT, texte: 'Première visite faite.' }],
    signalements: [{ identifiant: SIGNALEMENT_A_PRENDRE, nature: NATURES[0], description: 'Usager absent au domicile',
      signalePar: 'eesad.julie', signaleLe: MAINTENANT, prisEnChargePar: null as string | null,
      prisEnChargeLe: null as string | null, suite: null as string | null }],
  }];
  const orientations = [{
    identifiant: ORIENTATION_RECUE, nomUsager: 'Gagnon, Paul', service: SOINS, objet: 'Soins de plaie après chirurgie',
    motif: 'Aide au bain par l’EÉSAD', proposeeLe: MAINTENANT, echeance: '2026-11-27T15:00:00Z', statut: 'PROPOSEE',
    libelleStatut: 'Proposée', motifDeReponse: null as string | null, partageAdmis: true,
    commentaires: [] as { auteur: string; ecritLe: string; texte: string }[],
  }];

  const vuePartenaire = (p: (typeof partenaires)[number]) => {
    const actuelle = p.versions[p.versions.length - 1].fiche;
    const enCours = mandats.filter((m) => m.partenaire.identifiant === p.identifiant && m.enCours).length;
    return {
      identifiant: p.identifiant, fiche: actuelle, recoitDesOrientations: actuelle.statut === 'ACTIF',
      servicesCouverts: p.ententes.length > 0 ? [SOINS] : [], mandatsEnCours: enCours,
      capaciteAtteinte: actuelle.capacite !== null && enCours >= actuelle.capacite,
    };
  };
  const detail = (p: (typeof partenaires)[number]) => ({
    partenaire: vuePartenaire(p), versions: [...p.versions].reverse(), ententes: p.ententes, comptes: p.comptes,
  });
  const avis = () => [
    ...orientations.filter((o) => o.statut === 'PROPOSEE').map((o) => ({ nature: 'NOUVELLE_DEMANDE',
      libelle: 'Nouvelle demande à accepter ou à refuser', actionRequise: true, le: o.proposeeLe, reference: o.identifiant })),
    ...mandats.filter((m) => m.enCours).map((m) => ({ nature: 'ECHEANCE_DE_LA_DEMANDE',
      libelle: 'Échéance d’une demande confiée', actionRequise: true, le: m.echeance, reference: m.identifiant })),
    ...mandats.flatMap((m) => m.signalements.filter((s) => s.prisEnChargeLe).map((s) => ({
      nature: 'SIGNALEMENT_PRIS_EN_CHARGE', libelle: 'Signalement pris en charge par l’établissement', actionRequise: false,
      le: s.prisEnChargeLe, reference: m.identifiant }))),
  ];
  const portail = () => ({
    partenaire: { identifiant: EESAD, libelle: 'EÉSAD de la Côte' }, fonctions: FONCTIONS_DU_PORTAIL.get(page) ?? TOUTES_LES_FONCTIONS, avis: avis(),
    orientations, mandats, naturesDeSignalement: NATURES,
  });

  /**
   * L'historique des échanges d'une demande (US-599, ADR-0196), composé comme au serveur depuis les faits que la
   * doublure garde : l'orientation reçue et sa réponse, ses commentaires; le mandat, ses messages, ses signalements.
   */
  const echange = (le: string, nature: string, cote: 'ETABLISSEMENT' | 'PARTENAIRE', auteur: string, contenu: string | null,
                   mandat: string | null = null) => ({
    le, nature, cote, auteur, personne: auteur === 'inf.gagnon' ? 'Gagnon, Isabelle' : auteur,
    organisation: cote === 'PARTENAIRE' ? 'EÉSAD de la Côte' : 'Soutien à domicile Nord', mandat, contenu,
  });
  const historiqueDeLOrientation = (o: (typeof orientations)[number]) => [
    echange(o.proposeeLe, 'ORIENTATION_PROPOSEE', 'ETABLISSEMENT', 'inf.gagnon', o.motif),
    ...o.commentaires.map((c) => echange(c.ecritLe, 'COMMENTAIRE', 'PARTENAIRE', c.auteur, c.texte)),
    ...(o.statut === 'PROPOSEE' ? [] : [echange(o.proposeeLe, o.statut === 'ACCEPTEE' ? 'ORIENTATION_ACCEPTEE'
      : 'ORIENTATION_REFUSEE', 'PARTENAIRE', 'eesad.julie', o.motifDeReponse)]),
  ];
  const historiqueDuMandat = (m: (typeof mandats)[number]) => [
    echange(m.confieLe, 'ORIENTATION_PROPOSEE', 'ETABLISSEMENT', 'inf.gagnon', m.objet),
    echange(m.confieLe, 'ORIENTATION_ACCEPTEE', 'PARTENAIRE', m.acceptePar, null),
    ...m.messages.map((message) => echange(message.ecritLe, 'MESSAGE', message.cote as 'ETABLISSEMENT' | 'PARTENAIRE',
      message.auteur, message.texte, m.identifiant)),
    ...m.signalements.flatMap((g) => [echange(g.signaleLe, 'SIGNALEMENT', 'PARTENAIRE', g.signalePar, g.description,
      m.identifiant), ...(g.prisEnChargeLe ? [echange(g.prisEnChargeLe, 'SIGNALEMENT_PRIS_EN_CHARGE', 'ETABLISSEMENT',
      g.prisEnChargePar ?? '', g.suite, m.identifiant)] : [])]),
    ...(m.termineLe ? [echange(m.termineLe, 'MANDAT_TERMINE', 'ETABLISSEMENT', m.terminePar ?? '', m.motifDeFin,
      m.identifiant)] : []),
  ];

  /** La fiche saisie, vérifiée comme le serait le domaine : le premier défaut est dit en clair. */
  const refusDeFiche = (saisie: Record<string, unknown>): string | null => {
    const liste = (cle: string) => (saisie[cle] as unknown[] | undefined) ?? [];
    if (!String(saisie['nom'] ?? '').trim()) return 'Un partenaire est nommé.';
    if (!saisie['type']) return 'Une valeur de « Types de partenaires et de prestataires » est obligatoire.';
    if (!saisie['telephone'] && !saisie['courriel']) return 'Donnez au moins un téléphone ou un courriel pour joindre le partenaire.';
    if (liste('territoires').length === 0) return 'Nommez au moins un territoire desservi par le partenaire.';
    if (liste('services').length === 0) return 'Nommez au moins un service offert par le partenaire.';
    if (liste('responsables').length === 0) return 'Nommez au moins un responsable chez le partenaire.';
    if (saisie['statut'] === 'SUSPENDU' && !saisie['motif']) return 'Une suspension dit pourquoi le partenaire est suspendu.';
    return null;
  };
  const versFiche = (saisie: Record<string, unknown>) => {
    const type = TYPES.find((t) => t.id === saisie['type']) ?? TYPES[0];
    const statut = saisie['statut'] === 'SUSPENDU' ? 'SUSPENDU' : 'ACTIF';
    return { ...fiche(String(saisie['nom']), type, statut, (saisie['motif'] as string | null) ?? null),
      telephone: (saisie['telephone'] as string | null) ?? null, courriel: (saisie['courriel'] as string | null) ?? null,
      responsables: saisie['responsables'] as ReturnType<typeof fiche>['responsables'] };
  };

  await page.route('**/api/referentiels/type-de-partenaire', (route) => route.fulfill({ json: TYPES }));

  // Critère 8.4 (ADR-0077) : les disponibilités déclarées par le partenaire, la plus récente d'abord.
  const disponibilites: { du: string; au: string; places: number; precision: string | null; par: string; le: string }[] = [
    { du: '2026-11-20', au: '2026-12-31', places: 3, precision: 'Équipe de jour', par: 'eesad.julie', le: '2026-11-20T09:00' }];
  const vueDisponibilites = (partenaire: string) => ({ partenaire, aujourdhui: disponibilites[0] ?? null,
    declarees: disponibilites });
  await page.route('**/api/partenaires**', async (route) => {
    const morceaux = new URL(route.request().url()).pathname.split('/').slice(3);
    const methode = route.request().method();
    if (estPartenaire()) return probleme(route, 403, 'Permission requise absente : partenaires.repertoire.consulter');
    if (morceaux[1] === 'disponibilites') return route.fulfill({ json: vueDisponibilites(morceaux[0]) });
    if (morceaux.length === 0) {
      if (methode === 'GET') return route.fulfill({ json: partenaires.map(vuePartenaire) });
      const refus = refusDeFiche(corps(route));
      if (refus) return probleme(route, 422, refus);
      const nouveau = { identifiant: `p0000001-0000-4000-8000-${String(partenaires.length + 1).padStart(12, '0')}`,
        versions: [{ numero: 1, auteur: moi(), inscriteLe: MAINTENANT, fiche: versFiche(corps(route)) }],
        ententes: [] as Record<string, unknown>[], comptes: [] as Record<string, unknown>[] };
      partenaires.push(nouveau as (typeof partenaires)[number]);
      return route.fulfill({ status: 201, json: detail(nouveau as (typeof partenaires)[number]) });
    }
    const partenaire = partenaires.find((p) => p.identifiant === morceaux[0]);
    if (!partenaire) return probleme(route, 404, `Partenaire introuvable : ${morceaux[0]}`);
    const geste = morceaux[1];
    if (!geste) return route.fulfill({ json: detail(partenaire) });
    const saisie = corps(route);
    if (geste === 'versions') {
      const refus = refusDeFiche(saisie);
      if (refus) return probleme(route, 422, refus);
      partenaire.versions.push({ numero: partenaire.versions.length + 1, auteur: moi(), inscriteLe: MAINTENANT,
        fiche: versFiche(saisie) as (typeof partenaire.versions)[number]['fiche'] });
      return route.fulfill({ json: detail(partenaire) });
    }
    if (geste === 'ententes') {
      if (!saisie['reference'] || ((saisie['services'] as unknown[] | undefined) ?? []).length === 0) {
        return probleme(route, 422, 'Une entente couvre au moins un service.');
      }
      partenaire.ententes.push({ identifiant: `n${partenaire.ententes.length + 2}`, reference: saisie['reference'],
        services: [SOINS], debut: saisie['debut'], fin: saisie['fin'] ?? null, enVigueur: true, inscritePar: moi(),
        inscriteLe: MAINTENANT });
      return route.fulfill({ status: 201, json: detail(partenaire) });
    }
    if (morceaux[3] === 'retrait') {
      const compte = partenaire.comptes.find((c) => c['identifiant'] === morceaux[2]);
      if (!compte) return probleme(route, 404, 'Rattachement introuvable.');
      if (!String(saisie['motif'] ?? '').trim()) return probleme(route, 422, 'Un retrait de compte dit qui l’a retiré, quand et pourquoi.');
      Object.assign(compte, { actif: false, retirePar: moi(), retireLe: MAINTENANT, motifDuRetrait: saisie['motif'] });
      return route.fulfill({ json: detail(partenaire) });
    }
    if (!String(saisie['compte'] ?? '').trim()) return probleme(route, 404, 'Compte introuvable.');
    partenaire.comptes.push({ identifiant: `c${partenaire.comptes.length + 2}`, compte: saisie['compte'], rattachePar: moi(),
      rattacheLe: MAINTENANT, actif: true, retirePar: null, retireLe: null, motifDuRetrait: null } as never);
    return route.fulfill({ status: 201, json: detail(partenaire) });
  });

  // Pièces ouvertes aux partenaires (critères 8.2 et 8.4, ADR-0080) : rien par défaut, une pièce disponible.
  const pieceDuDossier = { piece: 'pj000001-0000-4000-8000-000000000001', titre: 'Ordonnance de pansements',
    categorie: 'Ordonnance', nomDuFichier: 'ordonnance.pdf' };
  const partages: { identifiant: string; mandat: string; piece: string; titre: string; categorie: string | null;
    nomDuFichier: string | null; par: string; le: string; actif: boolean }[] = [];
  const vuePartages = (mandat: string) => ({ mandat, partages: partages.filter((p) => p.mandat === mandat),
    disponibles: partages.some((p) => p.mandat === mandat && p.actif) ? [] : [pieceDuDossier] });

  // Services rendus hors plan, déclarés par le partenaire (critère 8.5, ADR-0081).
  const servicesDeclares: { identifiant: string; mandat: string; rendu: string; dureeEnMinutes: number;
    description: string; declarePar: string; declareLe: string; etat: string; motif: string | null;
    decidePar: string | null; decideLe: string | null }[] = [];

  // Pièces déposées par le partenaire, en quarantaine (critère 8.4, ADR-0089) : aucun antivirus branché.
  const categoriesDuDossier = [{ identifiant: 'cp000001-0000-4000-8000-000000000001', libelle: 'Document clinique' }];
  const depots: { identifiant: string; mandat: string; titre: string; nomDuFichier: string; typeDuContenu: string;
    taille: number; empreinte: string; analyse: string; detailDeLAnalyse: string | null; deposePar: string;
    deposeLe: string; etat: string; motif: string | null; decidePar: string | null; decideLe: string | null }[] = [];
  const vueDepots = (mandat: string) => ({ mandat, depots: depots.filter((un) => un.mandat === mandat),
    categories: categoriesDuDossier });

  await page.route('**/api/mandats-partenaires**', async (route) => {
    const morceaux = new URL(route.request().url()).pathname.split('/').slice(3);
    if (estPartenaire()) return probleme(route, 403, 'Permission requise absente : partenaires.mandats.consulter');
    if (morceaux.length === 0) return route.fulfill({ json: mandats });
    if (morceaux[0] === 'demandes' && morceaux[2] === 'historique') {
      const echanges = mandats.filter((m) => m.demande === morceaux[1]).flatMap(historiqueDuMandat);
      return route.fulfill({ json: { demande: morceaux[1], contenuRetenu: false, echanges } });
    }
    const saisie = corps(route);
    if (morceaux[0] === 'signalements') {
      const mandat = mandats.find((m) => m.signalements.some((s) => s.identifiant === morceaux[1]));
      const signalement = mandat?.signalements.find((s) => s.identifiant === morceaux[1]);
      if (!mandat || !signalement) return probleme(route, 404, 'Signalement introuvable.');
      if (!String(saisie['suite'] ?? '').trim()) return probleme(route, 422, 'Une prise en charge dit qui l’a faite, quand et quelle suite elle donne.');
      Object.assign(signalement, { prisEnChargePar: moi(), prisEnChargeLe: MAINTENANT, suite: saisie['suite'] });
      return route.fulfill({ json: mandat });
    }
    const mandat = mandats.find((m) => m.identifiant === morceaux[0]);
    if (!mandat) return probleme(route, 404, 'Mandat introuvable.');
    if (morceaux[1] === 'pieces-deposees') {
      if (route.request().method() === 'GET' && !morceaux[2]) return route.fulfill({ json: vueDepots(mandat.identifiant) });
      const depot = depots.find((un) => un.identifiant === morceaux[2] && un.mandat === mandat.identifiant);
      if (!depot) return probleme(route, 404, 'Pièce déposée introuvable.');
      if (morceaux[3] === 'contenu') {
        return route.fulfill({ body: '%PDF-1.7 rapport', contentType: 'application/pdf',
          headers: { 'content-disposition': `attachment; filename="${depot.nomDuFichier}"`, 'cache-control': 'no-store',
            'x-content-type-options': 'nosniff' } });
      }
      if (depot.etat !== 'EN_QUARANTAINE') return probleme(route, 422, 'Cette pièce déposée a déjà été acceptée ou refusée.');
      if (morceaux[3] === 'refus') {
        if (!String(saisie['motif'] ?? '').trim()) return probleme(route, 422, 'Refuser une pièce déposée exige un motif.');
        Object.assign(depot, { etat: 'REFUSEE', motif: saisie['motif'], decidePar: moi(), decideLe: '2026-11-24T11:00' });
        return route.fulfill({ json: vueDepots(mandat.identifiant) });
      }
      if (!saisie['categorie']) return probleme(route, 422, 'Choisissez la catégorie où verser la pièce au dossier.');
      Object.assign(depot, { etat: 'ACCEPTEE', decidePar: moi(), decideLe: '2026-11-24T11:00' });
      return route.fulfill({ json: { pieceAuDossier: 'pj000009-0000-4000-8000-000000000001', analyse: depot.analyse,
        file: vueDepots(mandat.identifiant) } });
    }
    if (morceaux[1] === 'services-declares') {
      if (route.request().method() === 'GET') {
        return route.fulfill({ json: servicesDeclares.filter((un) => un.mandat === mandat.identifiant) });
      }
      const service = servicesDeclares.find((un) => un.identifiant === morceaux[2]);
      if (!service) return probleme(route, 404, 'Service déclaré introuvable.');
      if (service.etat !== 'A_DECIDER') return probleme(route, 422, 'Ce service déclaré a déjà été reconnu ou contesté.');
      if (saisie['reconnu'] === false && !String(saisie['motif'] ?? '').trim()) {
        return probleme(route, 422, 'Contester un service déclaré exige un motif.');
      }
      Object.assign(service, { etat: saisie['reconnu'] ? 'RECONNU' : 'CONTESTE', motif: saisie['motif'] ?? null,
        decidePar: moi(), decideLe: '2026-11-24T11:00' });
      return route.fulfill({ json: servicesDeclares.filter((un) => un.mandat === mandat.identifiant) });
    }
    if (morceaux[1] === 'pieces') {
      if (route.request().method() === 'GET') return route.fulfill({ json: vuePartages(mandat.identifiant) });
      if (!mandat.enCours) return probleme(route, 422, 'Ce mandat a pris fin : il ne s’y partage plus rien.');
      if (morceaux[3] === 'retrait') {
        const partage = partages.find((p) => p.identifiant === morceaux[2]);
        if (!partage) return probleme(route, 404, 'Partage introuvable.');
        partage.actif = false;
        return route.fulfill({ json: vuePartages(mandat.identifiant) });
      }
      if (saisie['piece'] !== pieceDuDossier.piece) return probleme(route, 404, 'Pièce introuvable au dossier de l’usager.');
      partages.unshift({ identifiant: `pp000001-0000-4000-8000-${String(partages.length + 1).padStart(12, '0')}`,
        mandat: mandat.identifiant, piece: pieceDuDossier.piece, titre: pieceDuDossier.titre,
        categorie: pieceDuDossier.categorie, nomDuFichier: pieceDuDossier.nomDuFichier, par: moi(),
        le: '2026-11-24T10:00', actif: true });
      return route.fulfill({ status: 201, json: vuePartages(mandat.identifiant) });
    }
    if (!mandat.enCours) return probleme(route, 422, 'Ce mandat a pris fin : il ne s’y échange plus rien.');
    if (morceaux[1] === 'fin') {
      if (!String(saisie['motif'] ?? '').trim()) return probleme(route, 422, 'La fin d’un mandat dit qui y a mis fin, quand et pourquoi.');
      Object.assign(mandat, { enCours: false, terminePar: moi(), termineLe: MAINTENANT, motifDeFin: saisie['motif'] });
      return route.fulfill({ json: mandat });
    }
    if (!String(saisie['texte'] ?? '').trim()) return probleme(route, 422, 'Un message porte un texte.');
    mandat.messages.push({ auteur: moi(), cote: 'ETABLISSEMENT', ecritLe: MAINTENANT, texte: String(saisie['texte']) });
    return route.fulfill({ json: mandat });
  });

  await page.route('**/api/portail-partenaire**', async (route) => {
    const morceaux = new URL(route.request().url()).pathname.split('/').slice(3);
    if (!estPartenaire()) return probleme(route, 403, 'Permission requise absente : partenaires.portail.utiliser');
    if (morceaux.length === 0) return route.fulfill({ json: portail() });
    if (morceaux[0] === 'pieces-deposees') return route.fulfill({ json: depots });
    if (morceaux[0] === 'mandats' && morceaux[2] === 'pieces-deposees') {
      // Le corps est un formulaire en plusieurs parties : le contenu du fichier décide, comme au serveur.
      const mandat = mandats.find((m) => m.identifiant === morceaux[1]);
      if (!mandat || !mandat.enCours) return probleme(route, 422, 'Ce mandat a pris fin : il ne s’y échange plus rien.');
      const brut = route.request().postDataBuffer()?.toString('latin1') ?? '';
      const titre = /name="titre"\r\n\r\n([^\r]*)/.exec(brut)?.[1] ?? '';
      const fichier = /name="fichier"; filename="([^"]*)"\r\nContent-Type: ([^\r]*)\r\n\r\n/.exec(brut);
      const contenu = fichier ? brut.slice(brut.indexOf(fichier[0]) + fichier[0].length) : '';
      if (!fichier || !contenu.startsWith('%PDF-')) {
        return probleme(route, 422, 'Seuls les fichiers PDF, JPEG et PNG se déposent : le contenu reçu n’en est pas un.');
      }
      if (fichier[2] !== 'application/pdf') {
        return probleme(route, 422, 'Le contenu du fichier (application/pdf) ne correspond pas au type déclaré.');
      }
      depots.unshift({ identifiant: `dp000001-0000-4000-8000-${String(depots.length + 1).padStart(12, '0')}`,
        mandat: mandat.identifiant, titre: Buffer.from(titre, 'latin1').toString('utf8'),
        nomDuFichier: fichier[1].split(/[\\/]/).pop() ?? 'document.pdf', typeDuContenu: 'application/pdf',
        taille: contenu.length, empreinte: '0'.repeat(64), analyse: 'NON_ANALYSE',
        detailDeLAnalyse: 'Aucun analyseur antivirus n’est branché : l’organisme doit en choisir un (ADR-0089).',
        deposePar: moi(), deposeLe: '2026-11-24T10:00', etat: 'EN_QUARANTAINE', motif: null, decidePar: null,
        decideLe: null });
      return route.fulfill({ status: 201, json: depots });
    }
    const saisie = corps(route);
    if (morceaux[0] === 'disponibilites') {
      if (route.request().method() === 'POST') {
        if (String(saisie['au'] ?? '') < '2026-11-24') {
          return probleme(route, 422, 'Une disponibilité se déclare pour aujourd\'hui ou plus tard.');
        }
        disponibilites.unshift({ du: String(saisie['du']), au: String(saisie['au']), places: Number(saisie['places']),
          precision: (saisie['precision'] as string | null) ?? null, par: moi(), le: '2026-11-24T10:00' });
        return route.fulfill({ status: 201, json: vueDisponibilites('moi') });
      }
      return route.fulfill({ json: vueDisponibilites('moi') });
    }
    if (morceaux[0] === 'services-declares') return route.fulfill({ json: servicesDeclares });
    if (morceaux[0] === 'mandats' && morceaux[2] === 'services-declares') {
      const mandat = mandats.find((m) => m.identifiant === morceaux[1]);
      if (!mandat || !mandat.enCours) return probleme(route, 422, 'Ce mandat n’est pas en cours.');
      if (String(saisie['rendu'] ?? '') > '2026-11-24') return probleme(route, 422, 'Un service se déclare une fois rendu, pas à l’avance.');
      servicesDeclares.unshift({ identifiant: `sd000001-0000-4000-8000-${String(servicesDeclares.length + 1).padStart(12, '0')}`,
        mandat: mandat.identifiant, rendu: String(saisie['rendu']), dureeEnMinutes: Number(saisie['dureeEnMinutes']),
        description: String(saisie['description']), declarePar: moi(), declareLe: '2026-11-24T10:00', etat: 'A_DECIDER',
        motif: null, decidePar: null, decideLe: null });
      return route.fulfill({ status: 201, json: servicesDeclares });
    }
    if (morceaux[0] === 'pieces') {
      const lisibles = partages.filter((p) => p.actif && mandats.some((m) => m.identifiant === p.mandat && m.enCours));
      if (!morceaux[1]) return route.fulfill({ json: lisibles });
      const partage = lisibles.find((p) => p.identifiant === morceaux[1]);
      if (!partage) return probleme(route, 404, 'Pièce partagée introuvable.');
      return route.fulfill({ body: '%PDF-1.7 ordonnance', contentType: 'application/pdf',
        headers: { 'content-disposition': 'attachment; filename="ordonnance.pdf"' } });
    }
    if (morceaux[0] === 'orientations') {
      const orientation = orientations.find((o) => o.identifiant === morceaux[1]);
      if (!orientation) return probleme(route, 404, 'Orientation introuvable.');
      if (morceaux[2] === 'historique') {
        return route.fulfill({ json: { demande: 'd0000009-0000-4000-8000-000000000001', contenuRetenu: false,
          echanges: historiqueDeLOrientation(orientation) } });
      }
      if (morceaux[2] === 'commentaires') {
        if (!String(saisie['texte'] ?? '').trim()) return probleme(route, 422, 'Un commentaire porte un texte.');
        orientation.commentaires.push({ auteur: moi(), ecritLe: MAINTENANT, texte: String(saisie['texte']) });
        return route.fulfill({ json: portail() });
      }
      if (saisie['statut'] === 'REFUSEE' && !String(saisie['motif'] ?? '').trim()) {
        return probleme(route, 422, 'Un refus ou un retrait d’orientation exige un motif.');
      }
      const accepte = saisie['statut'] === 'ACCEPTEE';
      Object.assign(orientation, { statut: accepte ? 'ACCEPTEE' : 'REFUSEE', libelleStatut: accepte ? 'Acceptée' : 'Refusée',
        motifDeReponse: (saisie['motif'] as string | null) ?? null });
      if (accepte) {
        mandats.push({ ...mandats[0], identifiant: 'm0000001-0000-4000-8000-000000000002', nomUsager: orientation.nomUsager,
          objet: orientation.objet, messages: [], signalements: [], enCours: true, terminePar: null, termineLe: null,
          motifDeFin: null });
      }
      return route.fulfill({ json: portail() });
    }
    const mandat = mandats.find((m) => m.identifiant === morceaux[1]);
    if (!mandat) return probleme(route, 404, 'Mandat introuvable.');
    if (!mandat.enCours) return probleme(route, 422, 'Ce mandat a pris fin : il ne s’y échange plus rien.');
    if (morceaux[2] === 'signalements') {
      if (!saisie['nature'] || !String(saisie['description'] ?? '').trim()) {
        return probleme(route, 422, 'Un signalement a une nature et une description.');
      }
      mandat.signalements.unshift({ identifiant: `s${mandat.signalements.length + 2}`,
        nature: NATURES.find((n) => n.identifiant === saisie['nature']) ?? NATURES[0], description: String(saisie['description']),
        signalePar: moi(), signaleLe: MAINTENANT, prisEnChargePar: null, prisEnChargeLe: null, suite: null });
      return route.fulfill({ status: 201, json: portail() });
    }
    if (!String(saisie['texte'] ?? '').trim()) return probleme(route, 422, 'Un message porte un texte.');
    mandat.messages.push({ auteur: moi(), cote: 'PARTENAIRE', ecritLe: MAINTENANT, texte: String(saisie['texte']) });
    return route.fulfill({ json: portail() });
  });

  // Après la doublure des services rendus, dont le motif couvre cette adresse : celle-ci la précise.
  await page.route('**/api/services-rendus/partenaire/occurrences', async (route) => {
    if (!estPartenaire()) return probleme(route, 403, 'Permission requise absente : services-rendus.services.confirmer-pour-un-partenaire');
    return route.fulfill({ json: [{ occurrence: VISITE, jour: '2026-11-19', debut: '2026-11-19T09:00:00',
      usager: 'Tremblay, Louise', service: { id: SOINS_INFIRMIERS, libelle: 'Soins infirmiers' }, confirmee: false }] });
  });
}
