import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ANNULEE, DEPLACEE, RENCONTRE, VISITE, jourDEquipe, semaine } from './agenda-d-essai.spec';
import { GrilleDeLAgenda } from './grille-de-l-agenda';
import { Occurrence } from './service-planification';

/** US-575 (maquette E09 ⑤) : la grille de l'agenda — colonnes nommées, listes ordonnées de boutons au nom complet. */
describe('Grille de l’agenda', () => {
  let fixture: ComponentFixture<GrilleDeLAgenda>;

  function monter(entrees: Record<string, unknown>): HTMLElement {
    fixture = TestBed.createComponent(GrilleDeLAgenda);
    for (const [nom, valeur] of Object.entries(entrees)) {
      fixture.componentRef.setInput(nom, valeur);
    }
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  const texte = (element: Element | null | undefined) => (element as HTMLElement | null | undefined)?.innerText?.replace(/\s+/g, ' ').trim();

  it('vue Jour d’une équipe : « À assigner », puis une colonne par intervenant, chacune une région nommée', () => {
    const page = monter({ agenda: jourDEquipe(), membres: ['ts.cote', 'inf.tremblay', 'aux.roy'], parIntervenant: true });

    expect(page.querySelector('[role="group"]')?.getAttribute('aria-label')).toBe('Agenda, une colonne par intervenant');
    const colonnes = [...page.querySelectorAll('section')];
    expect(colonnes.map((colonne) => texte(colonne.querySelector('h3')))).toEqual([
      'À assigner 2 intervention(s), 1 h 00 prévue(s)',
      'aux.roy 0 intervention(s), 0 h 00 prévue(s)',
      'inf.tremblay 1 intervention(s), 0 h 45 prévue(s)',
      'ts.cote 1 intervention(s), 0 h 45 prévue(s)',
    ]);
    expect(colonnes[0].classList).toContain('calendrier__colonne--tiretee');
    expect(colonnes[0].getAttribute('aria-labelledby')).toBe(colonnes[0].querySelector('h3')!.id);
    expect(colonnes[1].querySelector('ol')!.getAttribute('aria-hidden')).withContext('liste vide, tue').toBe('true');
    expect(colonnes[1].querySelectorAll('li').length).toBe(0);
    expect(colonnes[1].querySelector('.calendrier__vide')!.textContent!.trim()).toBe('Aucune intervention ce jour-là.');
    expect(colonnes[0].querySelector('ol')!.getAttribute('aria-label')).toBe('Interventions, À assigner');
  });

  it('chaque bloc porte son nom complet et son état en mots, jamais par la seule couleur', () => {
    const page = monter({ agenda: jourDEquipe(), parIntervenant: true });
    const bloc = (id: string) => page.querySelector<HTMLButtonElement>(`[data-occurrence="${id}"]`)!;

    expect(texte(bloc('o-1'))).toBe(
      '08:30 à –09:15 Tremblay, Louise Soins de plaie · Visite à domicile · priorité Haute ⚠ Avertissement accepté ⚠ Consigne de sécurité');
    expect(bloc('o-1').querySelector('[aria-hidden="true"]')?.textContent).toBe('–');
    expect(texte(bloc('o-2'))).toContain('Sans usager');
    expect(texte(bloc('o-2'))).toContain('Non assignée');
    expect(bloc('o-2').classList).toContain('calendrier__plage--tiretee');
    expect(bloc('o-3').classList).toContain('calendrier__plage--barree');
    expect(texte(bloc('o-3'))).toContain('Annulée : Usagère hospitalisée');
    expect(texte(bloc('o-3'))).not.toContain('Non assignée');
    expect(bloc('o-3').getAttribute('data-statut')).toBe('ANNULEE');
    expect(texte(bloc('o-4'))).toContain('Déplacée');
  });

  it('l’occurrence choisie porte aria-current; un clic la remet au parent', () => {
    const page = monter({ agenda: jourDEquipe(), parIntervenant: true, choisie: 'o-2' });
    const choisies: Occurrence[] = [];
    fixture.componentInstance.choisir.subscribe((choisie) => choisies.push(choisie));

    expect([...page.querySelectorAll('[aria-current="true"]')].map((bloc) => bloc.getAttribute('data-occurrence')))
      .toEqual(['o-2']);
    page.querySelector<HTMLButtonElement>('[data-occurrence="o-1"]')!.click();
    expect(choisies).toEqual([VISITE]);
  });

  it('vue Semaine, ou agenda d’une personne : une colonne par jour', () => {
    const page = monter({ agenda: semaine() });

    expect(page.querySelector('[role="group"]')?.getAttribute('aria-label')).toBe('Agenda, une colonne par jour');
    const titres = [...page.querySelectorAll('h3')].map(texte);
    expect(titres.length).toBe(7);
    expect(titres[1]).toBe('Jour 2026-12-01 1 intervention(s)');
    expect(page.querySelectorAll('button').length).toBe(1);

    const equipeSurLaSemaine = monter({ agenda: { ...semaine(), portee: 'Équipe' }, parIntervenant: true });
    expect(equipeSurLaSemaine.querySelectorAll('h3').length).toBe(7);
  });

  it('une colonne où des interventions se chevauchent réserve 7,5 rem par voie; les autres gardent 7 rem', () => {
    const chevauchante = { ...ANNULEE, identifiant: 'o-5', debut: '14:15', fin: '14:45' };
    const page = monter({ agenda: jourDEquipe([ANNULEE, chevauchante, RENCONTRE]), membres: ['inf.tremblay'], parIntervenant: true });

    const gabarit = page.querySelector<HTMLElement>('.calendrier__grille')!.style.getPropertyValue('--gabarit');
    expect(gabarit).toBe('minmax(15rem, 1fr) minmax(7rem, 1fr)');
  });

  it('une journée chargée ne s’élargit plus au-delà de six voies : les autres colonnes ne sont jamais écrasées', () => {
    const simultanees = Array.from({ length: 9 }, (_, rang) => ({ ...ANNULEE, identifiant: `o-s${rang}`, debut: '14:15', fin: '14:45' }));
    const page = monter({ agenda: jourDEquipe(simultanees), membres: ['inf.tremblay'], parIntervenant: true });

    const gabarit = page.querySelector<HTMLElement>('.calendrier__grille')!.style.getPropertyValue('--gabarit');
    expect(gabarit).toBe('minmax(45rem, 1fr) minmax(7rem, 1fr)');
  });

  it('une occurrence conjointe paraît dans la colonne de chacun de ses participants', () => {
    const conjointe = { ...DEPLACEE, identifiant: 'o-9', participants: [
      { intervenant: 'inf.tremblay', motifDAcceptation: null, avertissementsAcceptes: [] },
      { intervenant: 'ext.gagnon', motifDAcceptation: null, avertissementsAcceptes: [] },
    ] };
    const page = monter({ agenda: jourDEquipe([conjointe, RENCONTRE, ANNULEE]), membres: ['inf.tremblay'], parIntervenant: true });

    expect([...page.querySelectorAll('h3')].map((titre) => texte(titre)?.split(' ')[0])).toEqual(['À', 'ext.gagnon', 'inf.tremblay']);
    expect(page.querySelectorAll('[data-occurrence="o-9"]').length).toBe(2);
  });
});
