import { Page, Route } from '@playwright/test';

import { identiteDuScenario } from './connexion';

/**
 * Doublure de l'administration des clients de l'API d'échange externe (critères 8.4 et 19.2, ADR-0096), avec un
 * état propre à la page que l'enregistrement et la révocation modifient — comme le serveur.
 *
 * <p>Reprend les règles du serveur qui se voient à l'écran : compte de service au seul rôle partenaire (les comptes
 * « svc.* » le sont ici), identifiant de client unique, au moins un scope connu, motif de révocation exigé,
 * révocation une seule fois. L'émetteur est celui du bac à sable Keycloak.
 */

const SCOPES = [
  { code: 'telesoin.demandes.lire', libelle: 'Lire les demandes orientées, les mandats, les services déclarés et les pièces déposées' },
  { code: 'telesoin.demandes.repondre', libelle: 'Accepter, refuser et commenter les demandes orientées' },
  { code: 'telesoin.mandats.echanger', libelle: 'Écrire à l’établissement sur un mandat en cours' },
  { code: 'telesoin.services.declarer', libelle: 'Déclarer les services rendus sous mandat' },
  { code: 'telesoin.pieces.deposer', libelle: 'Déposer une pièce sur un mandat en cours (en quarantaine)' },
  {
    code: 'telesoin.horaires.relever',
    libelle: 'Relever les horaires de rendez-vous en vigueur et planifiés (affectations, dates, heures, adresses, tâches)',
  },
] as const;

interface Client {
  identifiant: string;
  identifiantDeClient: string;
  compte: string;
  scopes: string[];
  liaisonAuCertificat: boolean;
  enregistrePar: string;
  enregistreLe: string;
  actif: boolean;
  revoquePar: string | null;
  revoqueLe: string | null;
  motifDeRevocation: string | null;
}

function probleme(route: Route, status: number, detail: string) {
  return route.fulfill({ status, contentType: 'application/problem+json', json: { status, detail } });
}

/** Le refus que le serveur opposerait à cet enregistrement, ou {@code null}. */
function refus(clients: readonly Client[], corps: Record<string, unknown>): [number, string] | null {
  const identifiant = String(corps['identifiantDeClient'] ?? '').trim();
  const compte = String(corps['compte'] ?? '').trim();
  const scopes = (corps['scopes'] as string[] | undefined) ?? [];
  if (!/^[A-Za-z0-9._:@/-]{1,255}$/.test(identifiant)) {
    return [422, 'L’identifiant de client compte de 1 à 255 caractères : lettres, chiffres et . _ : @ / - seulement.'];
  }
  if (!compte.startsWith('svc.')) {
    return [422, `Le compte « ${compte} » doit porter le rôle partenaire, et lui seul : un client externe n’emprunte jamais un compte d’intervenant ou d’administration.`];
  }
  if (clients.some((client) => client.identifiantDeClient === identifiant)) {
    return [422, `Un client externe porte déjà l’identifiant « ${identifiant} » sur la plateforme.`];
  }
  if (scopes.length === 0) {
    return [422, 'Accordez au moins un scope au client : sans scope, il n’ouvrirait rien.'];
  }
  return null;
}

export async function simulerLesClientsExternes(page: Page): Promise<void> {
  const moi = () => identiteDuScenario()?.identifiant ?? 'admin.etablissement';
  const clients: Client[] = [
    {
      identifiant: '00000000-0000-4000-8000-000000000096',
      identifiantDeClient: 'partenaire-alpha',
      compte: 'svc.eesad-de-la-cote',
      scopes: ['telesoin.demandes.lire', 'telesoin.demandes.repondre'],
      liaisonAuCertificat: false,
      enregistrePar: 'admin.etablissement',
      enregistreLe: '2026-11-24T17:00:00Z',
      actif: true,
      revoquePar: null,
      revoqueLe: null,
      motifDeRevocation: null,
    },
  ];

  await page.route('**/api/administration/clients-externes**', async (route) => {
    const adresse = new URL(route.request().url());
    const morceaux = adresse.pathname.split('/').slice(4).map(decodeURIComponent);
    const methode = route.request().method();
    const corps = (route.request().postDataJSON() ?? {}) as Record<string, unknown>;
    if (morceaux.length === 0 && methode === 'GET') {
      await route.fulfill({
        json: {
          emetteur: { configure: true, emetteur: 'http://localhost:8180/realms/telesoin-bac-a-sable', audience: 'telesoin-api-externe' },
          clientsExternes: { clients: [...clients].reverse(), scopes: SCOPES },
        },
      });
      return;
    }
    if (morceaux.length === 0 && methode === 'POST') {
      const refuse = refus(clients, corps);
      if (refuse) {
        await probleme(route, ...refuse);
        return;
      }
      const client: Client = {
        identifiant: `00000000-0000-4000-8000-${String(clients.length + 1).padStart(12, '0')}`,
        identifiantDeClient: String(corps['identifiantDeClient']).trim(),
        compte: String(corps['compte']).trim(),
        scopes: [...(corps['scopes'] as string[])].sort(),
        liaisonAuCertificat: corps['liaisonAuCertificat'] === true,
        enregistrePar: moi(),
        enregistreLe: new Date(Date.UTC(2026, 10, 24, 18, clients.length)).toISOString(),
        actif: true,
        revoquePar: null,
        revoqueLe: null,
        motifDeRevocation: null,
      };
      clients.push(client);
      await route.fulfill({ status: 201, json: client });
      return;
    }
    const client = clients.find((candidat) => candidat.identifiant === morceaux[0]);
    if (!client || morceaux[1] !== 'revocation') {
      await probleme(route, 404, `Client externe introuvable : ${morceaux[0]}`);
      return;
    }
    const motif = String(corps['motif'] ?? '').trim();
    if (!motif) {
      await probleme(route, 400, 'Le motif de la révocation est obligatoire.');
      return;
    }
    if (!client.actif) {
      await probleme(route, 422, 'Ce client externe est déjà révoqué.');
      return;
    }
    Object.assign(client, { actif: false, revoquePar: moi(), revoqueLe: '2026-11-24T19:00:00Z', motifDeRevocation: motif });
    await route.fulfill({ json: client });
  });
}
