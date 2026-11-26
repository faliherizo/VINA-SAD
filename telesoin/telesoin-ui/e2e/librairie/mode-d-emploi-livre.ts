import { existsSync, readFileSync, readdirSync } from 'node:fs';
import { basename, resolve } from 'node:path';

/**
 * FONC-S10 — le mode d'emploi <strong>livré</strong>, lu dans les ressources du serveur, au format
 * que publie {@code GET /api/aide}.
 *
 * <p>La doublure ne recopie pas le corpus dans une fixture : une copie dériverait du texte réel, et
 * les scénarios vérifieraient un mode d'emploi que personne ne lit. Elle reprend les fichiers mêmes
 * que charge DepotAideRessource, et leur mise en forme (une section par écran ou par parcours, les
 * étapes réunies ligne à ligne). Une autre langue se lit dans `aide/<langue>/modules`, avec repli français
 * par page (module), comme le fait le serveur (critère 1.2, ADR-0122).
 */
const RACINE = resolve(__dirname, '../../../telesoin-api/telesoin-infrastructure/src/main/resources/aide');
const REPERTOIRE = resolve(RACINE, 'modules');

export type LangueDuModeDEmploi = 'fr' | 'en';

export interface SectionPubliee {
  readonly titre: string;
  readonly pourQui: string;
  readonly roles: readonly string[];
  readonly contenu: string;
  readonly module: string;
  readonly surface: 'WEB' | 'MOBILE' | null;
  readonly ecran: string | null;
  readonly langue: LangueDuModeDEmploi;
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

const POUR_TOUT_LE_MONDE: Readonly<Record<LangueDuModeDEmploi, string>> = { fr: 'Tout le monde', en: 'Everyone' };

function sectionsDu(module: string, fichier: FichierDeModule, langue: LangueDuModeDEmploi): SectionPubliee[] {
  return [
    ...(fichier.ecrans ?? []).map((ecran) => ({
      titre: ecran.titre, pourQui: ecran.pourQui ?? '', roles: [], contenu: contenu(ecran), module,
      surface: ecran.surface ?? null, ecran: ecran.chemin ?? null, langue,
    })),
    ...(fichier.parcours ?? []).map((parcours) => ({
      titre: parcours.titre, pourQui: parcours.pourQui ?? '', roles: parcours.roles ?? [],
      contenu: contenu(parcours), module, surface: null, ecran: null, langue,
    })),
    ...(fichier.questions ?? []).map((question) => ({
      titre: question.question, pourQui: POUR_TOUT_LE_MONDE[langue], roles: [], contenu: question.reponse,
      module, surface: null, ecran: null, langue,
    })),
  ];
}

function lire(fichier: string): FichierDeModule {
  return JSON.parse(readFileSync(fichier, 'utf-8')) as FichierDeModule;
}

/** Toutes les sections livrées, module par module, dans la langue demandée (le français par défaut). */
export function modeDEmploiLivre(langue: LangueDuModeDEmploi = 'fr'): SectionPubliee[] {
  return readdirSync(REPERTOIRE)
    .filter((nom) => nom.endsWith('.json'))
    .sort()
    .flatMap((nom) => {
      const module = basename(nom, '.json');
      const traduit = resolve(RACINE, langue, 'modules', nom);
      return langue !== 'fr' && existsSync(traduit)
        ? sectionsDu(module, lire(traduit), langue)
        : sectionsDu(module, lire(resolve(REPERTOIRE, nom)), 'fr');
    });
}
