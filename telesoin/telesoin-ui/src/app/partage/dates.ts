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
export function enInstantDuJour(date: string, maintenant: Date): string {
  const midi = new Date(`${date}T12:00:00Z`);
  return (midi.getTime() > maintenant.getTime() ? maintenant : midi).toISOString();
}

/**
 * Le jour civil d'un instant (« AAAA-MM-JJ »), décalé d'un nombre de jours.
 *
 * <p>Remplace `toISOString().slice(0, 10)`, qui rend le jour <strong>UTC</strong> : à partir de
 * 19 h au Québec (20 h l'été), « aujourd'hui » valait déjà le lendemain — date proposée par défaut,
 * borne `max` d'un champ de date, fin de période d'une extraction.
 *
 * <p>Le décalage se compte sur le calendrier, non en heures : « il y a 90 jours » reste un jour
 * civil même lorsqu'un changement d'heure tombe dans l'intervalle.
 *
 * @param instant instant de référence — injecté, pour éprouver la limite du jour
 * @param decalageJours jours à ajouter (négatif : dans le passé)
 * @param fuseau fuseau IANA; à défaut, celui du navigateur
 */
export function jourCivil(instant: Date, decalageJours = 0, fuseau?: string): string {
  // Les parties nommées, et non la chaîne formatée : l'ordre et le séparateur d'une locale ne sont
  // pas un contrat.
  const parties: Record<string, number> = {};
  const format = new Intl.DateTimeFormat('en-CA', {
    timeZone: fuseau,
    year: 'numeric',
    month: 'numeric',
    day: 'numeric',
  });
  for (const { type, value } of format.formatToParts(instant)) {
    parties[type] = Number(value);
  }
  const jour = new Date(Date.UTC(parties['year'], parties['month'] - 1, parties['day'] + decalageJours));
  return jour.toISOString().slice(0, 10);
}

/**
 * Un instant du serveur (« …Z ») dit en clair, « AAAA-MM-JJ HH:MM », au fuseau du navigateur (DYN-05).
 *
 * <p>Remplace la troncature de la chaîne ISO, réservée aux heures locales : appliquée à un instant, elle montrait
 * l'heure UTC — une confirmation faite à 6 h au Québec se disait faite à 11 h.
 *
 * @param instant instant ISO 8601 rendu par le serveur
 * @param fuseau fuseau IANA; à défaut, celui du navigateur
 */
export function instantEnClair(instant: string | null | undefined, fuseau?: string): string {
  const date = instant ? new Date(instant) : null;
  if (!date || Number.isNaN(date.getTime())) {
    return '—';
  }
  const parties: Record<string, string> = {};
  const format = new Intl.DateTimeFormat('en-CA', {
    timeZone: fuseau, year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit',
    hourCycle: 'h23',
  });
  for (const { type, value } of format.formatToParts(date)) {
    parties[type] = value;
  }
  return `${parties['year']}-${parties['month']}-${parties['day']} ${parties['hour']}:${parties['minute']}`;
}
