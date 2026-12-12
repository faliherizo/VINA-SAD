// Le dossier de l'organisme : chaque relevé y entre d'un bloc (écrit à côté, puis renommé), jamais à moitié.
//
//   historique/AAAA-MM-JJTHH-MM-SSZ/  releve.json, releve.csv, releve.html, manifeste.json (empreintes SHA-256)
//   dernier/                          copie du plus récent relevé réussi, au même nom chaque jour
//   etat.json                         dernier succès, dernier échec : ce que la supervision lit
//   journal/AAAA-MM-JJ.log            une ligne JSON par événement
//   telesoin_releve.prom              métriques au format texte de Prometheus (collecteur « textfile »)
import { createHash, randomUUID } from 'node:crypto';
import { appendFile, mkdir, readdir, readFile, rename, rm, writeFile } from 'node:fs/promises';
import { join } from 'node:path';

const FICHIERS = ['releve.json', 'releve.csv', 'releve.html'];
const NOM_D_HISTORIQUE = /^(\d{4}-\d{2}-\d{2})T\d{2}-\d{2}-\d{2}Z$/;
const NOM_DE_JOURNAL = /^(\d{4}-\d{2}-\d{2})\.log$/;
const JOUR_MS = 86_400_000;

export function nomDHistorique(instant) {
  return `${instant.toISOString().slice(0, 19).replaceAll(':', '-')}Z`;
}

function empreinte(contenu) {
  return createHash('sha256').update(contenu).digest('hex');
}

async function ecrireLeBloc(dossier, contenus, manifeste) {
  await mkdir(dossier, { recursive: true });
  for (const [nom, contenu] of Object.entries(contenus)) await writeFile(join(dossier, nom), contenu, { mode: 0o640 });
  await writeFile(join(dossier, 'manifeste.json'), `${JSON.stringify(manifeste, null, 2)}\n`, { mode: 0o640 });
}

async function ecrireAtomiquement(chemin, contenu) {
  const provisoire = `${chemin}.${randomUUID()}.tmp`;
  await writeFile(provisoire, contenu, { mode: 0o640 });
  await rename(provisoire, chemin);
}

/** Le dépôt des relevés sous `racine`; `maintenant` est injecté pour les essais. */
export function depotDesReleves(racine, { maintenant = () => new Date() } = {}) {
  const historique = join(racine, 'historique');

  async function lireLEtat() {
    try {
      return JSON.parse(await readFile(join(racine, 'etat.json'), 'utf8'));
    } catch {
      return {};
    }
  }

  async function consignerLEtat(changements) {
    const etat = { ...(await lireLEtat()), ...changements };
    await ecrireAtomiquement(join(racine, 'etat.json'), `${JSON.stringify(etat, null, 2)}\n`);
    await ecrireAtomiquement(join(racine, 'telesoin_releve.prom'), metriques(etat));
    return etat;
  }

  return {
    lireLEtat,

    async preparer() {
      await mkdir(historique, { recursive: true });
      await mkdir(join(racine, 'journal'), { recursive: true });
    },

    /** Range un relevé complet; rend le dossier d'historique et le manifeste. */
    async deposer({ json, csv, html, resume }) {
      const instant = maintenant();
      const contenus = { 'releve.json': json, 'releve.csv': csv, 'releve.html': html };
      const manifeste = { ...resume, deposeLe: instant.toISOString(),
        fichiers: Object.fromEntries(FICHIERS.map((nom) => [nom, { sha256: empreinte(contenus[nom]),
          octets: Buffer.byteLength(contenus[nom]) }])) };
      const nom = nomDHistorique(instant);
      const enCours = join(racine, `.en-cours-${randomUUID()}`);
      await ecrireLeBloc(enCours, contenus, manifeste);
      await rename(enCours, join(historique, nom));
      const nouveau = join(racine, `.dernier-${randomUUID()}`);
      const ancien = join(racine, `.ancien-${randomUUID()}`);
      await ecrireLeBloc(nouveau, contenus, manifeste);
      await rename(join(racine, 'dernier'), ancien).catch(() => {});
      await rename(nouveau, join(racine, 'dernier'));
      await rm(ancien, { recursive: true, force: true });
      return { dossier: join(historique, nom), manifeste };
    },

    async succes(resume) {
      return consignerLEtat({ dernierSucces: maintenant().toISOString(), dernierResume: resume, echecsConsecutifs: 0 });
    },

    async echec(cause) {
      const etat = await lireLEtat();
      return consignerLEtat({ dernierEchec: maintenant().toISOString(), derniereCause: cause,
        echecsConsecutifs: (etat.echecsConsecutifs ?? 0) + 1 });
    },

    /** Retire l'historique et les journaux des jours antérieurs à J−`jours` (UTC); rend les noms retirés. */
    async elaguer(jours) {
      const limite = new Date(maintenant().getTime() - jours * JOUR_MS).toISOString().slice(0, 10);
      const retires = [];
      for (const [dossier, motif] of [[historique, NOM_D_HISTORIQUE], [join(racine, 'journal'), NOM_DE_JOURNAL]]) {
        for (const nom of await readdir(dossier).catch(() => [])) {
          const trouve = motif.exec(nom);
          if (trouve && trouve[1] < limite) {
            await rm(join(dossier, nom), { recursive: true, force: true });
            retires.push(nom);
          }
        }
      }
      return retires;
    },

    async journaliser(entree) {
      const ligne = `${JSON.stringify(entree)}\n`;
      await appendFile(join(racine, 'journal', `${entree.instant.slice(0, 10)}.log`), ligne, { mode: 0o640 })
        .catch(() => {});
    },
  };
}

/** Les métriques du collecteur « textfile » de node_exporter : l'alerte se règle sur l'âge du dernier succès. */
export function metriques(etat) {
  const secondes = (iso) => (iso ? Math.floor(Date.parse(iso) / 1000) : 0);
  return [
    '# HELP telesoin_releve_dernier_succes_secondes Instant du dernier relevé réussi (epoch).',
    '# TYPE telesoin_releve_dernier_succes_secondes gauge',
    `telesoin_releve_dernier_succes_secondes ${secondes(etat.dernierSucces)}`,
    '# HELP telesoin_releve_dernier_echec_secondes Instant du dernier relevé manqué (epoch).',
    '# TYPE telesoin_releve_dernier_echec_secondes gauge',
    `telesoin_releve_dernier_echec_secondes ${secondes(etat.dernierEchec)}`,
    '# HELP telesoin_releve_echecs_consecutifs Relevés manqués depuis le dernier succès.',
    '# TYPE telesoin_releve_echecs_consecutifs gauge',
    `telesoin_releve_echecs_consecutifs ${etat.echecsConsecutifs ?? 0}`,
    '# HELP telesoin_releve_rendez_vous Rendez-vous du dernier relevé réussi.',
    '# TYPE telesoin_releve_rendez_vous gauge',
    `telesoin_releve_rendez_vous ${etat.dernierResume?.rendezVous ?? 0}`,
    '',
  ].join('\n');
}
