/** La présentation lisible d'un scénario du film (US-628), tirée de son JSON : même texte, mêmes gestes, même ordre. */

const duree = (secondes) => `${Math.floor(secondes / 60)} min ${String(secondes % 60).padStart(2, '0')} s`;
const puces = (lignes) => lignes.map((une) => `- ${une}`).join('\n');
const majuscule = (texte) => texte.charAt(0).toUpperCase() + texte.slice(1);

function enDiapositive(une, profil) {
  const criteres = une.criteres.join(', ');
  const titre = une.ecran.titre ? ` — titre « ${une.ecran.titre} »` : '';
  const gestes = une.gestes.map((geste, rang) => `| ${rang + 1} | ${geste.geste} | ${geste.voir} | ${geste.narration} |`);
  return `## Diapositive ${une.numero} — ${une.titre} (critère ${criteres})

**Ce que montre la diapositive** : ${une.sujet}

- **Carton-titre** (4 s, README § 4.1) : « ${criteres} — ${une.titre} » — ${profil} — ${une.id}.
- **Compte** : clé \`${une.compte}\`.
- **Écran** : \`${une.ecran.route}\`${titre}.
- **État de départ** : ${une.depart}

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
${gestes.join('\n')}

**Contrôles** :

${puces(une.controles)}
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : ${une.suite}
`;
}

export function ecrireLeScenario(nom, scenario) {
  const total = scenario.diapositives.reduce((somme, une) => somme + une.dureeCibleS, 0);
  const plan = scenario.diapositives.map((une) =>
    `| ${une.numero} | ${une.titre} | ${une.criteres.join(', ')} | \`${une.ecran.route}\` | ${duree(une.dureeCibleS)} |`);
  return `# ${majuscule(scenario.profil)} — démonstration

> Scénario de démonstration filmé de la campagne **US-628**. Méthode, ordre du film et contrôles : [README](README.md).
> Écrit par \`outils/ecrire-les-scenarios-du-film.mjs\` à partir de sa source unique,
> [\`donnees/profil-${nom}.json\`](donnees/profil-${nom}.json) : corriger le JSON, jamais ce fichier.

| | |
|---|---|
| Comptes | ${scenario.identifiant} |
| Rôles | ${scenario.roles.map((role) => `\`${role}\``).join(', ')} |
| Surface | ${scenario.surface} |
| Place dans le film | ${scenario.parties.map((partie) => partie.place).join(' ; ')} |

**Préalables, hors champ** :

${puces(scenario.prealables)}

**Remise en état** :

${puces(scenario.remise)}

## Plan de la présentation

| Diapositive | Exigence | Critère(s) | Écran | Durée cible |
|---:|---|---|---|---:|
${plan.join('\n')}
| | **Total** | | | **${duree(total)}** |

${scenario.diapositives.map((une) => enDiapositive(une, scenario.profil)).join('\n')}`;
}
