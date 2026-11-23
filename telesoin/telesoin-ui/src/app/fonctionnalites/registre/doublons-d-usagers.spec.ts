import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { DoublonsDUsagers, VueDoublon } from './doublons-d-usagers';

/** Doublons d'usagers (critère 19.7, ADR-0065) : fusionner, écarter, annuler, chaque geste motivé. */
describe('Doublons d’usagers', () => {
  let fixture: ComponentFixture<DoublonsDUsagers>;
  let http: HttpTestingController;
  const liste = urlApi('/api/registre-usagers/doublons');
  const louise = { identifiant: 'u-1', nom: 'Tremblay, Louise', nam: 'TREL 4853 1216', dateDeNaissance: '1948-03-12' };
  const paul = { identifiant: 'u-2', nom: 'Gagnon, Paul', nam: 'GAGP 4853 1216', dateDeNaissance: '1948-03-12' };
  const propose: VueDoublon = { identifiant: 'd-1', conserve: louise, verse: paul, origine: 'FUSION_A40',
    libelleOrigine: 'Fusion reçue de l’index patient (A40)', etat: 'PROPOSE', libelleEtat: 'À décider',
    signaleLe: '2027-03-01T15:00:00Z', decisions: [] };
  const fusionne: VueDoublon = { ...propose, identifiant: 'd-2', etat: 'FUSIONNE', libelleEtat: 'Fusionné',
    decisions: [{ etat: 'FUSIONNE', libelle: 'Fusionné', motif: 'Même personne', par: 'commis', le: '2027-03-01T16:00:00Z' }] };
  const ecarte: VueDoublon = { ...propose, identifiant: 'd-3', etat: 'ECARTE', libelleEtat: 'Écarté' };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function bouton(texte: string, dans: ParentNode = racine()): HTMLButtonElement | undefined {
    return Array.from(dans.querySelectorAll<HTMLButtonElement>('button')).find((b) => b.textContent?.trim().startsWith(texte));
  }

  function saisir(selecteur: string, valeur: string): void {
    const champ = racine().querySelector<HTMLInputElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({ imports: [DoublonsDUsagers], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(DoublonsDUsagers);
    fixture.detectChanges();
    const premiere = http.expectOne((r) => r.url === liste);
    expect(premiere.request.params.get('aDecider')).toBe('true');
    premiere.flush([propose, fusionne, ecarte]);
    await stabiliser();
  });

  afterEach(() => http.verify());

  it('montre les deux dossiers, propose fusionner ou écarter, annuler une fusion, rien pour un écarté', () => {
    const sections = racine().querySelectorAll('section');
    expect(sections[0].textContent).toContain('NAM TREL 4853 1216');
    expect(bouton('Fusionner', sections[0])!.disabled).toBeTrue();
    expect(bouton('Annuler la fusion', sections[1])).toBeDefined();
    expect(sections[1].textContent).toContain('Même personne');
    expect(sections[2].querySelector('form')).toBeNull();
  });

  it('fusionne, écarte et annule avec le motif saisi, puis recharge', async () => {
    for (const [geste, bout, section] of [['fusion', 'Fusionner', 0], ['ecart', 'Écarter', 0], ['annulation', 'Annuler la fusion', 1]] as const) {
      saisir(`#motif-${section === 0 ? 'd-1' : 'd-2'}`, ' Même personne ');
      bouton(bout, racine().querySelectorAll('section')[section])!.click();
      const requete = http.expectOne(urlApi(`/api/registre-usagers/doublons/${section === 0 ? 'd-1' : 'd-2'}/${geste}`));
      expect(requete.request.body).toEqual({ motif: 'Même personne' });
      requete.flush({ ...propose, libelleEtat: 'Décidé' });
      await stabiliser();
      http.expectOne((r) => r.url === liste).flush([propose, fusionne, ecarte]);
      await stabiliser();
    }
  });

  it('un refus laisse l’écran utilisable; les décidés s’affichent à la demande; une liste vide le dit', async () => {
    saisir('#motif-d-1', 'x');
    bouton('Fusionner')!.click();
    http.expectOne(urlApi('/api/registre-usagers/doublons/d-1/fusion')).flush({}, { status: 422, statusText: 'Refusé' });
    await stabiliser();
    racine().querySelector<HTMLInputElement>('#doublons-tous')!.click();
    const tous = http.expectOne((r) => r.url === liste);
    expect(tous.request.params.get('aDecider')).toBe('false');
    tous.flush({}, { status: 403, statusText: 'Interdit' });
    await stabiliser();
    expect(racine().textContent).toContain('Aucun doublon à décider');
  });
});
