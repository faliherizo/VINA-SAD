/**
 * Une date de formulaire (« AAAA-MM-JJ ») devient un instant.
 *
 * <p>Extrait du dossier de santé, où il était privé et donc inéprouvable, à l'occasion d'un défaut
 * qu'aucune relecture n'avait vu : la conversion visait <strong>midi UTC</strong>, ce qui est la
 * bonne convention pour une date passée — minuit produirait la veille pour tout fuseau à l'ouest de
 * Greenwich, c'est-à-dire pour le Québec, tous les jours de l'année.
 *
 * <p>Midi UTC correspond pourtant à <strong>huit heures du matin au Québec</strong>. Pour la date
 * du jour, toute saisie faite avant huit heures désignait donc un instant <em>à venir</em>, et le
 * serveur la refusait — « la date de constatation ne peut pas être dans le futur ». C'est
 * exactement l'heure de la relève de nuit et du début du quart du matin. Le défaut disparaissait
 * de lui-même à huit heures, ce qui explique qu'il ait survécu : personne ne le reproduisait
 * l'après-midi.
 *
 * <p>La règle retenue est le plus petit des deux — midi, ou maintenant. Une constatation faite à
 * six heures est datée de six heures, ce qui est d'ailleurs plus juste que midi.
 *
 * @param date jour saisi, au format « AAAA-MM-JJ »
 * @param maintenant instant de référence — injecté pour que la règle soit vérifiable ; une horloge
 *                   lue directement rendrait cette fonction inéprouvable une demi-journée sur deux,
 *                   ce qui est précisément la façon dont le défaut est passé
 */
export function enInstantDuJour(date: string, maintenant: Date = new Date()): string {
  const midi = new Date(`${date}T12:00:00Z`);
  return (midi.getTime() > maintenant.getTime() ? maintenant : midi).toISOString();
}
