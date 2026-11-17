import { readFileSync, readdirSync } from 'node:fs';
import { basename, resolve } from 'node:path';

/**
 * FONC-S10 — le mode d'emploi <strong>livré</strong>, lu dans les ressources du serveur, au format
 * que publie {@code GET /api/aide}.
 *
 * <p>La doublure ne recopie pas le corpus dans une fixture : une copie dériverait du texte réel, et
 * les scénarios vérifieraient un mode d'emploi que personne ne lit. Elle reprend les fichiers mêmes
 * que charge DepotAideRessource, et leur mise en forme (une section par écran ou par parcours, les
 * étapes réunies ligne à ligne).
 */
const REPERTOIRE = resolve(
  __dirname,
  '../../../telesoin-api/telesoin-infrastructure/src/main/resources/aide/modules',
);

export interface SectionPubliee {
  readonly titre: string;
  readonly pourQui: string;
  readonly roles: readonly string[];
  readonly contenu: string;
  readonly module: string;
  readonly surface: 'WEB' | 'MOBILE' | null;
  readonly ecran: string | null;
}

interface Etape {
  readonly titre: string;
  readonly texte: string;
}

interface Rubrique {
  readonly titre: string;
  readonly pourQui?: string;
  readonly roles?: readonly string[];
  readonly surface?: 'WEB' | 'MOBILE';
  readonly chemin?: string;
  readonly etapes: readonly Etape[];
}

interface FichierDeModule {
  readonly ecrans?: readonly Rubrique[];
  readonly parcours?: readonly Rubrique[];
  readonly questions?: readonly { question: string; reponse: string }[];
}

function contenu(rubrique: Rubrique): string {
  return rubrique.etapes.map((etape) => `${etape.titre} — ${etape.texte}`).join('\n');
}

function sectionsDu(module: string, fichier: FichierDeModule): SectionPubliee[] {
  return [
    ...(fichier.ecrans ?? []).map((ecran) => ({
      titre: ecran.titre, pourQui: ecran.pourQui ?? '', roles: [], contenu: contenu(ecran), module,
      surface: ecran.surface ?? null, ecran: ecran.chemin ?? null,
    })),
    ...(fichier.parcours ?? []).map((parcours) => ({
      titre: parcours.titre, pourQui: parcours.pourQui ?? '', roles: parcours.roles ?? [],
      contenu: contenu(parcours), module, surface: null, ecran: null,
    })),
    ...(fichier.questions ?? []).map((question) => ({
      titre: question.question, pourQui: 'Tout le monde', roles: [], contenu: question.reponse,
      module, surface: null, ecran: null,
    })),
  ];
}

/** Toutes les sections livrées, module par module. */
export function modeDEmploiLivre(): SectionPubliee[] {
  return readdirSync(REPERTOIRE)
    .filter((nom) => nom.endsWith('.json'))
    .sort()
    .flatMap((nom) => sectionsDu(
      basename(nom, '.json'),
      JSON.parse(readFileSync(resolve(REPERTOIRE, nom), 'utf-8')) as FichierDeModule,
    ));
}
