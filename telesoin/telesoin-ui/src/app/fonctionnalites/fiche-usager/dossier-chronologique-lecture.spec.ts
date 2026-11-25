import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { DossierChronologique } from './dossier-chronologique';

/**
 * Chronologie et historique du dossier (critères 3.4 et 3.6, ADR-0042) : détails, période, suite de la liste,
 * et refus dit en clair.
 */
describe('Dossier chronologique — lecture', () => {
  let fixture: ComponentFixture<DossierChronologique>;
  let http: HttpTestingController;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const texte = (): string => (racine().textContent ?? '').replace(/\s+/g, ' ');
  const bouton = (libelle: string): HTMLButtonElement =>
    [...racine().querySelectorAll('button')].find((candidat) => candidat.textContent?.includes(libelle))!;

  function saisir(selecteur: string, valeur: string): void {
    const champ = racine().querySelector<HTMLInputElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(champ instanceof HTMLSelectElement ? 'change' : 'input'));
    fixture.detectChanges();
  }

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((resolve) => setTimeout(resolve, 0));
      fixture.detectChanges();
    }
  }

  const CHRONOLOGIE = urlApi('/api/registre-usagers/u-1/dossier/chronologie');
  const HISTORIQUE = urlApi('/api/registre-usagers/u-1/dossier/historique');
  const lecture = (url = CHRONOLOGIE) => http.expectOne((requete) => requete.url === url);
  const element = (identifiant: string, plus: object = {}) => ({
    identifiant, rubrique: 'NOTE', rubriqueLibelle: 'Note', titre: `Note ${identifiant}`,
    effetA: '2026-11-20T14:00:00Z', consigneA: '2026-11-20T15:00:00Z', signalements: [], complements: [], ...plus,
  });
  const page = (elements: object[], numeroPage = 0, total = elements.length, taillePage = 25) =>
    ({ page: { elements, numeroPage, taillePage, total },
      rubriques: [{ code: 'NOTE', libelle: 'Note' }, { code: 'PLAN', libelle: 'Plan' }] });

  async function ouvrir(vue: 'chronologie' | 'historique', corps: object | null): Promise<void> {
    TestBed.configureTestingModule({
      imports: [DossierChronologique],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(DossierChronologique);
    fixture.componentRef.setInput('identifiant', 'u-1');
    fixture.componentRef.setInput('vue', vue);
    fixture.detectChanges();
    http.expectOne(urlApi('/api/organisation/equipes')).flush([{ identifiant: 'e-1', libelle: 'Équipe Limoilou' }]);
    const requete = lecture(vue === 'chronologie' ? CHRONOLOGIE : HISTORIQUE);
    if (corps) {
      requete.flush(corps);
    } else {
      requete.flush(null, { status: 403, statusText: 'Refusé' });
    }
    await stabiliser();
  }

  const details = (titre: string): HTMLButtonElement =>
    racine().querySelector<HTMLButtonElement>(`[aria-label="Détails — ${titre}"]`)!;

  afterEach(() => http.verify());

  it('déplie puis replie les détails : équipe nommée, élément lié par son titre', async () => {
    await ouvrir('chronologie', page([
      element('1', { equipe: 'e-1', lieA: '2' }),
      element('2', { equipe: 'e-inconnue', lieA: 'ancien' }),
    ]));
    details('Note 1').click();
    await stabiliser();
    expect(details('Note 1').getAttribute('aria-expanded')).toBe('true');
    expect(texte()).toContain('Équipe Limoilou');
    expect(texte()).toContain(`Note 2 du ${new Date('2026-11-20T14:00:00Z').toLocaleDateString('fr-CA')}`);

    details('Note 1').click();
    details('Note 2').click();
    await stabiliser();
    expect(details('Note 1').getAttribute('aria-expanded')).toBe('false');
    expect(texte()).withContext('équipe hors de la liste lisible').toContain('Équipe du dossier');
    expect(texte()).withContext('élément lié non chargé').toContain('Un élément plus ancien du dossier');
  });

  it('refuse une période à l’envers sans lire, puis l’applique corrigée et efface tout', async () => {
    await ouvrir('chronologie', page([]));
    expect(texte()).toContain('0 élément');
    expect(texte()).toContain('Aucun élément au dossier ne correspond à ces filtres.');
    bouton('Filtres').click();
    await stabiliser();
    saisir('input[name="du"]', '2026-11-20');
    saisir('input[name="au"]', '2026-11-01');
    bouton('Appliquer les filtres').click();
    await stabiliser();
    http.expectNone((requete) => requete.url === CHRONOLOGIE);
    expect(racine().querySelector('#erreur-periode')!.textContent).toContain('doit précéder ou égaler');
    expect(racine().querySelector('input[name="du"]')!.getAttribute('aria-invalid')).toBe('true');

    saisir('input[name="au"]', '2026-11-20');
    bouton('Appliquer les filtres').click();
    const requete = lecture();
    expect([requete.request.params.get('du'), requete.request.params.get('au')]).toEqual(['2026-11-20', '2026-11-20']);
    requete.flush(page([]));
    await stabiliser();
    expect(racine().querySelector('#erreur-periode')).toBeNull();
    expect(texte()).toContain('Filtres (2 actifs)');

    bouton('Effacer les filtres').click();
    const effacee = lecture();
    expect(effacee.request.params.has('du')).toBeFalse();
    effacee.flush(page([element('1')]));
    await stabiliser();
    expect(texte()).not.toContain('actifs)');
    expect(racine().querySelector<HTMLInputElement>('input[name="du"]')!.value).toBe('');
  });

  it('décocher une rubrique la retire des filtres appliqués', async () => {
    await ouvrir('chronologie', page([]));
    bouton('Filtres').click();
    await stabiliser();
    const cases = racine().querySelectorAll<HTMLInputElement>('input[type="checkbox"]');
    cases[0].click();
    cases[1].click();
    cases[0].click();
    bouton('Appliquer les filtres').click();
    const requete = lecture();
    expect(requete.request.params.getAll('rubriques')).toEqual(['PLAN']);
    requete.flush(page([]));
    await stabiliser();
  });

  it('« Afficher plus » ajoute la page suivante avec les mêmes filtres, jusqu’à la fin', async () => {
    await ouvrir('chronologie', page([element('1')], 0, 2, 1));
    expect(texte()).toContain('2 éléments');
    bouton('Afficher plus').click();
    const requete = lecture();
    expect(requete.request.params.get('page')).toBe('1');
    requete.flush(page([element('2')], 1, 2, 1));
    await stabiliser();
    expect(racine().querySelectorAll('ol.liste > li').length).toBe(2);
    expect(bouton('Afficher plus')).toBeUndefined();
  });

  it('l’historique dit qui a modifié quoi, sans filtre d’équipe, et s’allonge de même', async () => {
    const ligne = (identifiant: string) => ({ identifiant, rubrique: 'PLAN', rubriqueLibelle: 'Plan',
      objet: `Plan ${identifiant}`, changements: ['Échéance repoussée'], auteur: 'inf.roy',
      consigneeA: '2026-11-20T14:00:00Z' });
    await ouvrir('historique', page([ligne('1')], 0, 2, 1));
    expect(racine().querySelector('h1')!.textContent).toContain('Historique du dossier');
    expect(texte()).toContain('2 modifications');
    expect(texte()).toContain('Échéance repoussée');
    expect(texte()).toContain('par inf.roy');

    bouton('Filtres').click();
    await stabiliser();
    expect(racine().querySelector('select[name="equipe"]')).toBeNull();
    bouton('Afficher plus').click();
    lecture(HISTORIQUE).flush(page([ligne('2')], 1, 2, 1));
    await stabiliser();
    expect(racine().querySelectorAll('ol.liste > li').length).toBe(2);
  });

  it('un dossier refusé le dit en clair, sans liste ni suite; l’effacement des filtres relit', async () => {
    await ouvrir('chronologie', null);
    expect(texte()).toContain('Chronologie du dossier indisponible');
    expect(texte()).toContain('ne peut pas être lu avec votre habilitation');
    expect(racine().querySelector('ol.liste')).toBeNull();
    expect(bouton('Afficher plus')).toBeUndefined();

    bouton('Filtres').click();
    await stabiliser();
    bouton('Effacer les filtres').click();
    lecture().flush(page([element('1')]));
    await stabiliser();
    expect(texte()).withContext('le refus levé, la liste revient').toContain('Note 1');
    expect(texte()).not.toContain('indisponible');
  });
});
