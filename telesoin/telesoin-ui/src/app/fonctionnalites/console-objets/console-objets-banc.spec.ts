import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { ConsoleObjets } from './console-objets';

/** Banc d'essai : la trame simulée ou relevée passe au décodeur, et le verdict s'annonce au lecteur d'écran. */
describe('Console des objets connectés — banc d’essai', () => {
  let fixture: ComponentFixture<ConsoleObjets>;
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

  const SIMULATION = urlApi('/api/objets-connectes/simulation');
  const BANC = urlApi('/api/objets-connectes/banc-essai');
  const MODELE = { code: 'OXY', fabricant: 'Nonin', modele: '3230', famille: 'OXYMETRE', libelleFamille: 'Oxymètre',
    libelleProtocole: 'BLE', libelleFormat: 'Hexadécimal', exigeUnePasserelle: true, parametresRecueillis: [] };
  const annonce = (): string => racine().querySelector('[role="status"]')!.textContent!.trim();

  beforeEach(async () => {
    TestBed.configureTestingModule({
      imports: [ConsoleObjets],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(ContexteUtilisateur).definir({ identifiant: 'c', nomAffichage: 'C', etablissement: 'SQ-CN',
      nomEtablissement: 'CN', roles: ['ROLE_TS_PARC'] });
    fixture = TestBed.createComponent(ConsoleObjets);
    fixture.detectChanges();
    http.expectOne(urlApi('/api/objets-connectes/modeles')).flush([MODELE]);
    await stabiliser();
    saisir('#modele-a-eprouver', 'OXY');
  });

  afterEach(() => http.verify());

  it('rien n’est annoncé avant un essai; la fiche du modèle choisi dit ce qu’il exige', () => {
    expect(annonce()).toBe('');
    expect(texte()).toContain('Requise');
  });

  it('simule la valeur saisie et annonce le nombre de mesures extraites', async () => {
    saisir('input[type="number"]', '91');
    bouton('Émettre une trame simulée').click();
    const simulation = http.expectOne(SIMULATION);
    expect(simulation.request.body).toEqual(jasmine.objectContaining({ codeModele: 'OXY', valeur: 91 }));
    simulation.flush({ numeroDeSerie: 'BANC-ESSAI', codeModele: 'OXY', chargeHexadecimale: null, champs: { spo2: '91' } });
    await stabiliser();
    http.expectOne(BANC).flush({ decodee: true, codeModele: 'OXY', format: 'HEX', libelleFormat: 'Hexadécimal',
      protocole: 'BLE', lectures: [{ parametre: 'SPO2', libelleParametre: 'SpO2', valeur: 91, unite: '%',
        codeLoinc: '', priseA: '2026-11-20T10:00:00Z' }] });
    await stabiliser();
    expect(annonce()).toBe('Trame comprise : 1 mesure(s) extraite(s).');
    expect(racine().querySelector('.charge code')!.textContent).withContext('sans charge, les champs lus')
      .toBe('{"spo2":"91"}');
    expect(racine().querySelector('tbody')!.textContent).withContext('code LOINC absent').toContain('—');
  });

  it('une trame sans charge ni champs montre un tiret, et un motif absent ne s’annonce pas « null »', async () => {
    bouton('Émettre une trame simulée').click();
    http.expectOne(SIMULATION).flush({ numeroDeSerie: 'B', codeModele: 'OXY', chargeHexadecimale: null, champs: null });
    await stabiliser();
    http.expectOne(BANC).flush({ decodee: false, lectures: [], motifDEchec: null });
    await stabiliser();
    expect(racine().querySelector('.charge code')!.textContent).toBe('—');
    expect(annonce()).toBe('Trame non comprise.');
  });

  it('décode une charge relevée, dit pourquoi elle n’est pas comprise, et n’ouvre pas la mise en service', async () => {
    expect(bouton('Décoder cette charge').disabled).withContext('sans charge').toBeTrue();
    saisir('input[placeholder="015E004800EA0708150E1835"]', '0A');
    bouton('Décoder cette charge').click();
    const requete = http.expectOne(BANC);
    expect(requete.request.body).toEqual({ codeModele: 'OXY', chargeHexadecimale: '0A' });
    requete.flush({ decodee: false, lectures: [], motifDEchec: 'Trame trop courte' });
    await stabiliser();
    expect(annonce()).toBe('Trame non comprise. Trame trop courte');
    expect(bouton('Entrer au parc')).toBeUndefined();
  });

  it('sans modèle choisi, la mise en service ne part pas', async () => {
    saisir('input[placeholder="015E004800EA0708150E1835"]', '0A');
    bouton('Décoder cette charge').click();
    http.expectOne(BANC).flush({ decodee: true, libelleFormat: 'H', lectures: [] });
    await stabiliser();
    saisir('input[placeholder="OXY-2026-0042"]', 'OXY-1');
    saisir('#modele-a-eprouver', '');
    bouton('Entrer au parc').click();
    http.expectNone(urlApi('/api/parc'));
    await stabiliser();
    expect(texte()).not.toContain('Prêt à être apparié.');
  });
});
