// Moteur d'étapes idempotentes pour la configuration d'Entra ID et du Key Vault (ADR-0162).
//
// Une étape lit d'abord l'état (« lire ») : présent, rien n'est créé. Absent, elle crée (« creer ») et retient la
// valeur produite (« capturer ») pour les étapes suivantes, qui la citent sous la forme {{nom}}. Relancer le plan
// complet ne change donc rien à ce qui est déjà en place : c'est la condition pour l'exécuter à chaque palier.
//
// Secrets : une valeur à déposer (« entree ») ou un secret produit par Entra (« versLeCoffre ») passe d'une commande à
// l'autre par l'entrée standard, sans jamais être affiché, journalisé ni retenu.

export class ErreurDEtape extends Error {}

const REFERENCE = /\{\{([A-Za-z][A-Za-z0-9]*)\}\}/g;

export function substituer(argv, valeurs) {
  return argv.map((argument) => argument.replace(REFERENCE, (_, nom) => {
    if (!(nom in valeurs)) throw new ErreurDEtape(`valeur {{${nom}}} citée avant d'avoir été produite`);
    return valeurs[nom];
  }));
}

function lireLEtat(etape, valeurs, { executeur }) {
  if (!etape.lire || etape.toujours) return '';
  const { code, sortie } = executeur.executer(substituer(etape.lire, valeurs));
  return code === 0 ? sortie.trim() : '';
}

function creer(etape, valeurs, { executeur, simulation }) {
  const options = etape.entree ? { entree: etape.entree() } : {};
  const { code, sortie, erreur } = executeur.executer(substituer(etape.creer, valeurs), options);
  if (code !== 0) throw new ErreurDEtape(`${etape.titre} : échec (code ${code}) ${erreur.trim()}`);
  if (etape.versLeCoffre) {
    const depot = executeur.executer(substituer(etape.versLeCoffre, valeurs), { entree: sortie.trim() });
    if (depot.code !== 0) throw new ErreurDEtape(`${etape.titre} : dépôt au coffre en échec (code ${depot.code})`);
    return '';
  }
  if (etape.capturer && !simulation && !sortie.trim()) throw new ErreurDEtape(`${etape.titre} : aucune valeur rendue`);
  return simulation ? `<${etape.capturer}>` : sortie.trim();
}

// Rend les valeurs capturées (identifiants d'application, de principal…), jamais un secret.
export function executerLesEtapes(etapes, { executeur, simulation = false, journal = () => {}, valeurs = {} }) {
  const produites = { ...valeurs };
  for (const etape of etapes) {
    const existant = lireLEtat(etape, produites, { executeur });
    if (existant) {
      journal(`déjà en place : ${etape.titre}`);
      if (etape.capturer) produites[etape.capturer] = existant;
      continue;
    }
    journal(`${simulation ? 'serait fait' : 'fait'} : ${etape.titre}`);
    const valeur = creer(etape, produites, { executeur, simulation });
    if (etape.capturer) produites[etape.capturer] = valeur;
  }
  return produites;
}
