import { execFileSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { homedir } from 'node:os';
import { join } from 'node:path';

import { Echange, aLHeure } from './console';

/**
 * Les API des systèmes simulés de la pile de tournage (`deploiement/tournage/docker-compose.systemes-simules.yml`),
 * publiées sur la boucle locale. Leurs jetons sont tirés au hasard par la pile et restent hors du dépôt.
 */
const REGLAGES = join(process.env['TELESOIN_TOURNAGE_DOSSIER'] ?? join(homedir(), '.telesoin-tournage'), '.env');

function reglage(cle: string): string {
  const valeur = new RegExp(`^${cle}=(.*)$`, 'm').exec(readFileSync(REGLAGES, 'utf8'))?.[1];
  if (!valeur) throw new Error(`${cle} absent de ${REGLAGES} : monter la pile avec TELESOIN_TOURNAGE_SYSTEMES=oui.`);
  return valeur;
}

async function appeler<T>(base: string, cleDuJeton: string, chemin: string, corps?: { readonly methode: string; readonly valeur: unknown }): Promise<T> {
  const reponse = await fetch(`${base}${chemin}`, {
    method: corps?.methode ?? 'GET',
    headers: { Authorization: `Bearer ${reglage(cleDuJeton)}`, ...(corps ? { 'Content-Type': 'application/json' } : {}) },
    ...(corps ? { body: JSON.stringify(corps.valeur) } : {}),
  });
  if (!reponse.ok) throw new Error(`${chemin} : ${reponse.status} ${await reponse.text()}`);
  return (await reponse.json().catch(() => undefined)) as T;
}

// ————— Banc HL7 et SFTP : engin d'intégration, dépôt I-CLSC, hôpital, dossier clinique —————

const BANC = 'http://127.0.0.1:14491';
const JETON_DU_BANC = 'TELESOIN_DEPOT_ICLSC_JETON';

export interface EntreeDuBanc {
  readonly instant: string; readonly sens: string; readonly canal: string; readonly type: string; readonly identifiant: string;
  readonly verdict: string; readonly code: string; readonly explication: string; readonly contenu: string; readonly taille: number;
}

export const journalDuBanc = (filtre: string): Promise<readonly EntreeDuBanc[]> =>
  appeler(BANC, JETON_DU_BANC, `/api/journal?limite=200&${filtre}`);

export const reglerLeRecepteur = (comportement: 'accepter' | 'coupure'): Promise<void> =>
  appeler(BANC, JETON_DU_BANC, '/api/recepteur/reglage', { methode: 'PUT', valeur: { comportement } });

export interface BilanDEmission { readonly verdict: string; readonly etapes: readonly { readonly type: string; readonly obtenu: string }[] }

/** L'hôpital simulé émet un message à Télésoin, et juge l'accusé reçu. */
export const emettreVersTelesoin = (scenario: string, identifiantPatient?: string): Promise<BilanDEmission> =>
  appeler(BANC, JETON_DU_BANC, '/api/emissions', {
    methode: 'POST', valeur: { scenario, hote: 'api', port: 2575, prefixe: `F${Date.now().toString(36).toUpperCase()}`, tentatives: 3, ...(identifiantPatient ? { identifiantPatient } : {}) },
  });

const DEPOT = 'telesoin-tournage-depot-iclsc-1';

export interface FichierRecu { readonly nom: string; readonly contenu: string }

/** Les fichiers de lot HL7 que Télésoin a déposés chez I-CLSC simulé depuis cet instant, le plus récent d'abord. */
export function fichiersRecusParICLSC(depuis: string): readonly FichierRecu[] {
  const dansLeDepot = (commande: string): string => execFileSync('docker', ['exec', DEPOT, 'sh', '-c', commande], { encoding: 'utf8' });
  const seuil = Math.floor(Date.parse(depuis) / 1000);
  const noms = dansLeDepot(`cd /var/vbh/sftp/entrant && find . -name '*.hl7' -newermt @${seuil} | sort -r`).split('\n').filter(Boolean);
  return noms.map((nom) => ({
    nom: nom.replace('./', ''), contenu: dansLeDepot(`cat "/var/vbh/sftp/entrant/${nom}"`).replace(/\r/g, '\n'),
  }));
}

export interface FaitDICLSC {
  readonly nature: string; readonly identifiant: string; readonly objet: string; readonly service: string; readonly detail: string;
}

/** Un lot au format d'hypothèse TSI1 (ADR-0112), déposé par I-CLSC simulé là où Télésoin relève. Rend son texte. */
export function deposerUnLot(etablissement: string, faits: readonly FaitDICLSC[]): { readonly nom: string; readonly contenu: string } {
  const instant = new Date().toISOString().replace(/\.\d+Z$/, 'Z');
  const numero = `ICLSC-${instant.replace(/\D/g, '')}`;
  const lignes = faits.map((un, rang) => `FA|${un.nature}|${numero}-${rang + 1}|${un.identifiant}|${un.objet}|${instant}|${un.service}|${un.detail}`);
  const empreinte = createHash('sha256').update(lignes.map((une) => `${une}\n`).join('')).digest('hex');
  const contenu = [`EN|TSI1|${etablissement}|${numero}|${instant}|${faits.length}`, ...lignes, `FIN|${faits.length}|${empreinte}`].join('\n');
  const nom = `${numero}.tsi`;
  execFileSync('docker', ['exec', '-i', DEPOT, 'sh', '-c', `cat > "/var/vbh/sftp/sortant/${nom}"`], { input: `${contenu}\n` });
  return { nom, contenu };
}

export const enEchange = (une: EntreeDuBanc): Echange => ({
  heure: aLHeure(une.instant), quoi: `${une.type || 'Fichier'} — ${une.identifiant}`,
  resultat: [une.code, une.explication].filter(Boolean).join(' — ') || une.verdict, contenu: une.contenu.replace(/\r/g, '\n'),
});

// ————— Index patient, notifications mobiles, boîte de courriels —————

export interface PersonneDeLIndex { readonly nom: string; readonly prenom: string; readonly nam: string }
export const personnesDeLIndex = (nom: string): Promise<unknown> =>
  appeler('http://127.0.0.1:14492', 'TELESOIN_INDEX_PATIENT_JETON', `/api/personnes?nom=${encodeURIComponent(nom)}`);

export const requetesPoussees = (): Promise<readonly Readonly<Record<string, unknown>>[]> =>
  appeler('http://127.0.0.1:14493', 'TELESOIN_POUSSEE_BANC_JETON', '/banc/requetes');

export const inscrireALIndex = (personne: Readonly<Record<string, string>>): Promise<void> =>
  appeler('http://127.0.0.1:14492', 'TELESOIN_INDEX_PATIENT_JETON', '/api/personnes', { methode: 'POST', valeur: personne });

const BOITE = `http://127.0.0.1:${process.env['TELESOIN_PORT_BOITE_DE_DEMONSTRATION'] ?? '18026'}`;

export interface MessageRemis { readonly sujet: string; readonly a: string; readonly texte: string; readonly recuA: string }

/** Courriels et textos simulés arrivent dans la même boîte, lue ici par son API. */
export async function messagesRemis(depuis: string): Promise<readonly MessageRemis[]> {
  const lus = await (await fetch(`${BOITE}/api/v1/messages?limit=20`)).json() as
    { messages: readonly { ID: string; Subject: string; Created: string; To: readonly { Address: string }[] }[] };
  return Promise.all(lus.messages.filter(({ Created }) => Date.parse(Created) >= Date.parse(depuis)).map(async (un) => {
    const { Text } = await (await fetch(`${BOITE}/api/v1/message/${un.ID}`)).json() as { Text: string };
    return { sujet: un.Subject, a: un.To.map(({ Address }) => Address).join(', '), texte: Text, recuA: un.Created };
  }));
}

/** Le journal d'audit de VinaSign : l'action et l'empreinte reçue. Rien d'autre de Télésoin n'y entre. */
export function signaturesChezVinaSign(depuis: string): readonly Echange[] {
  const lignes = execFileSync('docker', ['exec', 'telesoin-tournage-vinasign-base-1', 'psql', '-qtA', '-F', '|', '-U', 'vinasign',
    '-d', 'vinasign', '-c', `select to_char(survenu_le at time zone 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"'), action, cible
      from journal_audit where survenu_le >= '${new Date(depuis).toISOString()}' order by survenu_le desc limit 4`], { encoding: 'utf8' });
  return lignes.split('\n').filter(Boolean).map((ligne) => {
    const [instant, action, cible] = ligne.split('|') as [string, string, string];
    return { heure: aLHeure(instant), quoi: action.replace(/-/g, ' '), resultat: 'Consigné', contenu: `Empreinte SHA-256 : ${cible}` };
  });
}
