import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { MesAcces, UsagerAccessible } from './mes-acces';

/** Ce qu'un proche aidant ou un milieu de vie lit de chaque personne : son nom, ce qu'elle permet, et ce qu'elle refuse. */
describe('MesAcces', () => {
  const USAGER = '11111111-1111-4111-8111-111111111111';
  const acces = (valeurs: Partial<UsagerAccessible> = {}): UsagerAccessible => ({
    usager: USAGER, nomUsager: 'Tremblay, Louise', etablissement: 'SQ-CN', typeDeLien: 'lien', libelleLien: 'Proche aidant',
    peutSaisir: true, recoitDesNotifications: true, suiviOuvert: true, codeProtocole: 'MPOC',
    consentementDepuis: '2026-12-05T16:03:57Z', ...valeurs,
  });
  let ecran: ComponentFixture<MesAcces>;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [MesAcces], providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    ecran = TestBed.createComponent(MesAcces);
    ecran.detectChanges();
  });

  afterEach(() => http.verify());

  const requete = () => http.expectOne(urlApi('/api/espace-usager/mes-acces'));
  const texte = (): string => ecran.nativeElement.textContent;
  async function peindre(): Promise<void> {
    await ecran.whenStable();
    ecran.detectChanges();
  }

  it('attend, puis nomme la personne et ouvre son suivi', async () => {
    expect(ecran.nativeElement.querySelector('.squelette')).not.toBeNull();
    requete().flush([acces()]);
    await peindre();
    expect(ecran.nativeElement.querySelector('.usager strong').textContent.trim()).toBe('Tremblay, Louise');
    expect(ecran.nativeElement.querySelectorAll('.droits--absent').length).toBe(0);
    expect(ecran.nativeElement.querySelector('.usager a').getAttribute('href')).toBe(`/mon-espace/${USAGER}`);
  });

  it('sans nom lisible, abrège un long identifiant et garde un court tel quel', async () => {
    requete().flush([acces({ nomUsager: null }), acces({ usager: 'court', nomUsager: null })]);
    await peindre();
    const noms = [...ecran.nativeElement.querySelectorAll('.usager strong')].map((nom: HTMLElement) => nom.textContent?.trim());
    expect(noms).toEqual(['Usager 11111111', 'court']);
  });

  it('écrit ce qui n’est pas autorisé, et n’ouvre plus un suivi terminé', async () => {
    requete().flush([acces({ peutSaisir: false, recoitDesNotifications: false, suiviOuvert: false })]);
    await peindre();
    expect(ecran.nativeElement.querySelectorAll('.droits--absent').length).toBe(2);
    expect(texte()).toContain('non autorisé');
    expect(ecran.nativeElement.querySelector('.usager a')).toBeNull();
    expect(ecran.nativeElement.querySelector('.clos')).not.toBeNull();
  });

  it('un refus du serveur laisse l’état vide, dit en toutes lettres', async () => {
    requete().flush(null, { status: 403, statusText: 'Refusé' });
    await peindre();
    expect(ecran.nativeElement.querySelector('.ts-etat-vide')).not.toBeNull();
  });
});
