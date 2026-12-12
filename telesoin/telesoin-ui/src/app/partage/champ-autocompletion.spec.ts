import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ChampAutocompletion, Suggestion, suggererParmi } from './champ-autocompletion';

const GAGNON: Suggestion = { valeur: 'inf.gagnon', libelle: 'Émilie Gagnon', details: 'inf.gagnon' };
const GAUDET: Suggestion = { valeur: 'inf.gaudet', libelle: 'Marc Gaudet' };

/** Laisse s'écouler les suites de promesses sans dépendre des minuteries (l'horloge de Jasmine est installée). */
async function vider(): Promise<void> {
  for (let tour = 0; tour < 5; tour++) {
    await Promise.resolve();
  }
}

/** Dès trois caractères, le champ propose ce que le serveur admettra; la saisie reste libre. */
describe('Champ à autocomplétion', () => {
  let fixture: ComponentFixture<ChampAutocompletion>;
  let rechercher: jasmine.Spy<(saisie: string) => Promise<readonly Suggestion[]>>;

  beforeEach(() => {
    jasmine.clock().install();
    rechercher = jasmine.createSpy('rechercher').and.resolveTo([GAGNON, GAUDET]);
    fixture = TestBed.createComponent(ChampAutocompletion);
    fixture.componentRef.setInput('identifiant', 'qui');
    fixture.componentRef.setInput('intitule', 'Confier à');
    fixture.componentRef.setInput('rechercher', rechercher);
    fixture.detectChanges();
  });

  afterEach(() => jasmine.clock().uninstall());

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const champ = (): HTMLInputElement => racine().querySelector<HTMLInputElement>('#qui')!;
  const liste = (): HTMLUListElement => racine().querySelector<HTMLUListElement>('[role="listbox"]')!;
  const options = (): HTMLLIElement[] => Array.from(racine().querySelectorAll<HTMLLIElement>('[role="option"]'));
  const etat = (): string => racine().querySelector('[role="status"]')!.textContent!.trim();

  function taper(saisie: string): void {
    champ().value = saisie;
    champ().dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  async function laisserChercher(): Promise<void> {
    jasmine.clock().tick(250);
    await vider();
    fixture.detectChanges();
  }

  function touche(key: string): KeyboardEvent {
    const evenement = new KeyboardEvent('keydown', { key, cancelable: true, bubbles: true });
    champ().dispatchEvent(evenement);
    fixture.detectChanges();
    return evenement;
  }

  it('est une combobox nommée par son intitulé, liée à sa liste et à son état', () => {
    expect(champ().getAttribute('role')).toBe('combobox');
    expect(racine().querySelector('label')!.getAttribute('for')).toBe('qui');
    expect(champ().getAttribute('aria-controls')).toBe('qui-suggestions');
    expect(champ().getAttribute('aria-describedby')).toBe('qui-etat');
    expect(champ().getAttribute('aria-expanded')).toBe('false');
    expect(liste().hidden).toBeTrue();
    expect(etat()).toBe('Saisissez au moins 3 caractères pour obtenir des suggestions.');
  });

  it('n’interroge pas en deçà de trois caractères, et la saisie reste la valeur', async () => {
    taper('ga');
    await laisserChercher();

    expect(rechercher).not.toHaveBeenCalled();
    expect(fixture.componentInstance.valeur()).toBe('ga');
    expect(etat()).toContain('au moins 3 caractères');
  });

  it('attend la fin de la frappe, puis propose et annonce les suggestions', async () => {
    taper('gag');
    expect(etat()).toBe('Recherche…');
    taper(' gagn ');
    await laisserChercher();

    expect(rechercher).toHaveBeenCalledOnceWith('gagn');
    expect(champ().getAttribute('aria-expanded')).toBe('true');
    expect(options().map((option) => option.querySelector('strong')!.textContent!.trim())).toEqual(['Émilie Gagnon', 'Marc Gaudet']);
    expect(options()[0].textContent!.replace(/\s+/g, ' ').trim()).withContext('le nom accessible sépare le nom des détails')
      .toBe('Émilie Gagnon inf.gagnon');
    expect(options().map((option) => option.querySelector('.suggestion__details')?.textContent ?? null))
      .withContext('l’identifiant distingue deux homonymes; sans détail, rien n’est affiché')
      .toEqual(['inf.gagnon', null]);
    expect(etat()).toBe('2 suggestion(s) : flèches pour parcourir, Entrée pour choisir.');
  });

  it('se parcourt au clavier : flèches, Entrée choisit sans envoyer le formulaire, Échap referme', async () => {
    taper('gag');
    await laisserChercher();

    touche('ArrowUp');
    expect(champ().getAttribute('aria-activedescendant')).toBe('qui-suggestion-1');
    touche('ArrowDown');
    expect(champ().getAttribute('aria-activedescendant')).toBe('qui-suggestion-0');
    expect(options()[0].getAttribute('aria-selected')).toBe('true');

    const entree = touche('Enter');
    expect(entree.defaultPrevented).toBeTrue();
    expect(fixture.componentInstance.valeur()).toBe('inf.gagnon');
    expect(champ().getAttribute('aria-expanded')).toBe('false');

    touche('ArrowDown');
    expect(champ().getAttribute('aria-expanded')).toBe('true');
    const echap = touche('Escape');
    expect(echap.defaultPrevented).toBeTrue();
    expect(champ().getAttribute('aria-expanded')).toBe('false');
    expect(touche('Escape').defaultPrevented).withContext('liste fermée : Échap revient au dialogue').toBeFalse();
    expect(touche('Enter').defaultPrevented).withContext('rien de désigné : Entrée envoie le formulaire').toBeFalse();
  });

  it('se choisit à la souris, sans perdre le focus du champ', async () => {
    taper('gau');
    await laisserChercher();

    const appui = new MouseEvent('mousedown', { cancelable: true });
    options()[1].dispatchEvent(appui);
    expect(appui.defaultPrevented).toBeTrue();
    options()[1].click();
    fixture.detectChanges();

    expect(fixture.componentInstance.valeur()).toBe('inf.gaudet');
    expect(liste().hidden).toBeTrue();
  });

  it('remet la suggestion choisie entière à l’écran qui l’accueille, et rien pour une saisie libre', async () => {
    const choisies: Suggestion[] = [];
    fixture.componentInstance.choisie.subscribe((suggestion) => choisies.push(suggestion));
    taper('gag');
    await laisserChercher();
    expect(choisies).toEqual([]);

    options()[0].click();

    expect(choisies).toEqual([GAGNON]);
  });

  it('dit qu’aucune suggestion ne correspond, et les flèches n’ouvrent rien', async () => {
    rechercher.and.resolveTo([]);
    taper('zzz');
    await laisserChercher();

    expect(etat()).toBe('Aucune suggestion pour « zzz ».');
    expect(touche('ArrowDown').defaultPrevented).toBeFalse();
    expect(champ().getAttribute('aria-expanded')).toBe('false');
  });

  it('une recherche en échec ne propose rien plutôt qu’une liste périmée', async () => {
    rechercher.and.rejectWith(new Error('hors service'));
    taper('gag');
    await laisserChercher();

    expect(options()).toEqual([]);
    // « Aucune suggestion » ferait croire que la personne n'existe pas : l'échec se dit comme tel.
    expect(etat()).toBe('La recherche n’a pas abouti. Modifiez la saisie pour réessayer.');
  });

  it('une réponse tardive ne remplace pas une saisie plus récente', async () => {
    let repondre!: (suggestions: readonly Suggestion[]) => void;
    rechercher.and.returnValue(new Promise((resolution) => (repondre = resolution)));
    taper('gag');
    jasmine.clock().tick(250);
    taper('ga');
    repondre([GAGNON]);
    await vider();
    fixture.detectChanges();

    expect(options()).toEqual([]);
    expect(etat()).toContain('au moins 3 caractères');
  });

  it('se referme quand le champ perd le focus', async () => {
    taper('gag');
    await laisserChercher();
    champ().dispatchEvent(new Event('blur'));
    fixture.detectChanges();

    expect(liste().hidden).toBeTrue();
  });

  it('porte une aide lue avec le champ, avant l’état', () => {
    fixture.componentRef.setInput('aide', 'Parmi les usagers que vous suivez.');
    fixture.detectChanges();

    expect(champ().getAttribute('aria-describedby')).toBe('qui-aide qui-etat');
    expect(racine().querySelector('#qui-aide')!.textContent!.trim()).toBe('Parmi les usagers que vous suivez.');
  });

  it('peut montrer le libellé choisi plutôt que la valeur : un usager se lit à son nom', async () => {
    fixture.componentRef.setInput('afficherLeLibelle', true);
    const choisies: Suggestion[] = [];
    fixture.componentInstance.choisie.subscribe((suggestion) => choisies.push(suggestion));
    taper('gag');
    await laisserChercher();
    options()[0].click();
    fixture.detectChanges();

    expect(fixture.componentInstance.valeur()).toBe('Émilie Gagnon');
    expect(choisies).toEqual([GAGNON]);
  });
});

/** US-635 : les suggestions tirées d'une liste déjà reçue, bornée comme celles du serveur. */
describe('Suggestions parmi une liste déjà lue', () => {
  const liste: Suggestion[] = Array.from({ length: 12 }, (_, rang) => ({
    valeur: `inf.equipe${rang}`, libelle: `Équipe ${rang}`,
  }));

  it('attendent trois caractères, ignorent accents et casse, et s’arrêtent à dix', () => {
    expect(suggererParmi(liste, ' eq ')).toEqual([]);
    expect(suggererParmi(liste, 'EQUIPE').length).toBe(10);
    expect(suggererParmi(liste, 'équipe 11')).toEqual([{ valeur: 'inf.equipe11', libelle: 'Équipe 11' }]);
  });

  it('cherchent aussi dans la valeur et les détails', () => {
    const personnes: Suggestion[] = [
      { valeur: 'inf.roy', libelle: 'Anne Roy', details: 'bloqué' },
      { valeur: 'inf.cote', libelle: 'Paul Côté' },
    ];
    expect(suggererParmi(personnes, 'inf.r')).toEqual([personnes[0]]);
    expect(suggererParmi(personnes, 'bloq')).toEqual([personnes[0]]);
    expect(suggererParmi(personnes, 'cote')).toEqual([personnes[1]]);
  });
});
