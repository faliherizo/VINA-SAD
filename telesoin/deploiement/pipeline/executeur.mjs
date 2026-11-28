// Port d'exécution des commandes externes (az, helm, ssh, cosign, git) et ses deux adaptateurs.
//
// Contrat commun (essayé contre les deux adaptateurs, executeur.test.mjs) : executer(argv, { entree }) rend
// { code, sortie, erreur }; argv est un tableau — jamais une chaîne passée à un shell local, donc aucune injection
// possible côté poste. Une entrée (secret, archive) passe par l'entrée standard, jamais par argv, que « ps » montre.

import { spawnSync } from 'node:child_process';

// Affichage d'une commande, prête à être recopiée dans un terminal : rien d'autre ne l'emploie.
export function citer(argument) {
  const texte = String(argument);
  return /^[A-Za-z0-9_@%+=:,./{}<>-]+$/.test(texte) ? texte : `'${texte.replaceAll("'", "'\\''")}'`;
}

export function enLigne(argv) {
  return argv.map(citer).join(' ');
}

export class ExecuteurDeProcessus {
  #lancer;

  constructor({ lancer = spawnSync } = {}) {
    this.#lancer = lancer;
  }

  executer(argv, { entree } = {}) {
    const resultat = this.#lancer(argv[0], argv.slice(1), {
      input: entree, encoding: 'utf8', maxBuffer: 64 * 1024 * 1024, stdio: ['pipe', 'pipe', 'pipe'],
    });
    if (resultat.error) return { code: 127, sortie: '', erreur: resultat.error.message };
    return { code: resultat.status ?? 1, sortie: resultat.stdout ?? '', erreur: resultat.stderr ?? '' };
  }
}

// Mode « --simulation » : affiche ce qui serait exécuté, n'exécute rien, et rend une sortie vide — une lecture
// préalable (« existe-t-il déjà ? ») passe donc pour « absent », et la création qui suivrait est affichée aussi.
export class ExecuteurDeSimulation {
  #ecrire;

  constructor({ ecrire = (ligne) => process.stdout.write(`${ligne}\n`) } = {}) {
    this.#ecrire = ecrire;
    this.commandes = [];
  }

  executer(argv, { entree } = {}) {
    this.commandes.push(argv);
    const suffixe = entree === undefined ? '' : '   # entrée standard fournie, non affichée';
    this.#ecrire(`[simulation] ${enLigne(argv)}${suffixe}`);
    return { code: 0, sortie: '', erreur: '' };
  }
}
