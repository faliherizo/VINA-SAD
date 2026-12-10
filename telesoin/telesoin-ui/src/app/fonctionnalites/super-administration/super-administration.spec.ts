import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { SuperAdministration } from './super-administration';

/**
 * ADR-0204 — espace de super-administration de l'établissement.
 *
 * <p>Ce que ces essais gardent : la priorité comptée est celle que le soutien attribue (jamais la gravité
 * déclarée), une demande fermée n'est plus comptée, un module ne se désactive qu'après confirmation et le
 * socle ne se propose jamais, et une lecture refusée laisse l'écran utilisable.
 */
describe("Super-administration de l'établissement", () => {
  let fixture: ComponentFixture<SuperAdministration>;
  let http: HttpTestingController;
  let notifications: Notifications;

  const modules = urlApi('/api/etablissement/modules');
  const libelles = urlApi('/api/etablissement/modules/libelles');
  const demandes = urlApi('/api/soutien/demandes');
  const comptes = urlApi('/api/administration/comptes');

  const offerts = [
    { cle: 'plateforme', socle: true, actif: true, dependances: [] },
    { cle: 'education', socle: false, actif: true, dependances: ['plateforme'] },
    { cle: 'ia-assistance', socle: false, actif: false, dependances: ['education', 'inconnu'] },
  ];
  const demande = (numero: string, etat: string, priorite: string | null, graviteDeclaree = 'P1') => ({
    identifiant: numero,
    numero,
    demandeur: 'admin',
    categorie: 'ANOMALIE',
    objet: 'Objet',
    description: 'Description',
    graviteDeclaree,
    priorite,
    etat,
    ouvertA: '2026-12-01T10:00:00Z',
    priseEnCharge: { respect: 'EN_COURS' },
    resolution: { respect: 'EN_COURS' },
    faits: [],
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const attendre = () => new Promise((resolution) => setTimeout(resolution, 0));
  const texte = (selecteur: string) => page().querySelector(selecteur)?.textContent?.replace(/\s+/g, ' ').trim();

  function ligne(libelle: string): HTMLElement {
    return Array.from(page().querySelectorAll('li.module')).find(
      (li) => li.querySelector('.module__libelle')?.textContent?.trim() === libelle,
    ) as HTMLElement;
  }

  function bouton(racine: Element, libelle: string): HTMLButtonElement | undefined {
    return Array.from(racine.querySelectorAll('button')).find((b) => b.textContent?.trim().startsWith(libelle));
  }

  async function stabiliser(): Promise<void> {
    await attendre();
    fixture.detectChanges();
  }

  async function ouvrir(reponses: { demandes?: object[] | 'refus'; comptes?: object[] | 'refus' } = {}): Promise<void> {
    fixture = TestBed.createComponent(SuperAdministration);
    fixture.detectChanges();
    http.expectOne(libelles).flush([
      { cle: 'plateforme', libelle: 'Plateforme' },
      { cle: 'education', libelle: 'Contenu éducatif' },
      { cle: 'ia-assistance', libelle: 'Assistance par IA' },
    ]);
    http.expectOne(modules).flush(offerts);
    const lecture = http.expectOne(demandes);
    if (reponses.demandes === 'refus') {
      lecture.flush(null, { status: 403, statusText: 'Forbidden' });
    } else {
      lecture.flush(reponses.demandes ?? []);
    }
    const lesComptes = http.expectOne(comptes);
    if (reponses.comptes === 'refus') {
      lesComptes.flush(null, { status: 403, statusText: 'Forbidden' });
    } else {
      lesComptes.flush(reponses.comptes ?? []);
    }
    await stabiliser();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [SuperAdministration],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    notifications = TestBed.inject(Notifications);
  });

  afterEach(() => http.verify());

  it('compte les demandes en cours par priorité attribuée, et met à part celles à qualifier', async () => {
    await ouvrir({
      demandes: [
        demande('S-1', 'OUVERT', 'P1'),
        demande('S-2', 'PRIS_EN_CHARGE', 'P2', 'P4'),
        demande('S-3', 'RESOLU', 'P2'),
        demande('S-4', 'FERME', 'P3'),
        demande('S-5', 'OUVERT', null, 'P1'),
        demande('S-6', 'OUVERT', 'P4'),
      ],
    });

    const lignes = Array.from(page().querySelectorAll('li.priorite')).map((li) => [
      li.getAttribute('data-priorite'),
      li.querySelector('.priorite__nombre')?.textContent?.trim(),
    ]);
    expect(lignes).toEqual([
      ['P1', '1 en cours'],
      ['P2', '2 en cours'],
      ['P3', '0 en cours'],
      ['P4', '1 en cours'],
      ['a-qualifier', '1 en cours'],
    ]);
    expect(texte('li.priorite .priorite__nom')).toBe('Priorité P1');
    expect(page().querySelector('a[href="/demandes-de-soutien"]')).not.toBeNull();
  });

  it('dit que le soutien est indisponible quand sa lecture est refusée', async () => {
    await ouvrir({ demandes: 'refus' });

    expect(page().querySelectorAll('li.priorite').length).toBe(0);
    expect(texte('[aria-labelledby="titre-soutien"] .ts-carte__corps')).toContain('Indisponible pour le moment.');
  });

  it('résume les comptes actifs et verrouillés, et mène à leur gestion', async () => {
    await ouvrir({
      comptes: [
        { actif: true, verrouille: false },
        { actif: true, verrouille: true },
        { actif: false, verrouille: false },
      ],
    });

    expect(texte('.comptes')).toBe('2 comptes actifs sur 3');
    expect(texte('[aria-labelledby="titre-comptes"] .precision')).toBe('1 verrouillés');
    expect(page().querySelector('a[href="/administration"]')).not.toBeNull();
  });

  it('ne dit rien des verrous quand aucun compte n’est verrouillé, et tient une lecture refusée', async () => {
    await ouvrir({ comptes: [{ actif: true, verrouille: false }] });
    expect(page().querySelector('[aria-labelledby="titre-comptes"] .precision')).toBeNull();

    await ouvrir({ comptes: 'refus' });
    expect(texte('[aria-labelledby="titre-comptes"] .ts-carte__corps')).toContain('Indisponible pour le moment.');
  });

  it('nomme chaque module, son état et ce qu’il requiert; le socle ne se propose pas', async () => {
    await ouvrir();

    expect(ligne('Plateforme').querySelector('.module__etat')?.textContent?.trim()).toBe('Socle, toujours actif');
    expect(ligne('Plateforme').querySelector('button')).toBeNull();
    expect(ligne('Contenu éducatif').querySelector('.module__etat')?.textContent?.trim()).toBe('Actif');
    expect(ligne('Contenu éducatif').querySelector('.module__requis')?.textContent?.trim()).toBe('Requiert : Plateforme');
    expect(ligne('Assistance par IA').querySelector('.module__etat')?.textContent?.trim()).toBe('Inactif');
    expect(ligne('Assistance par IA').querySelector('.module__requis')?.textContent?.trim()).toBe(
      'Requiert : Contenu éducatif · inconnu',
    );
  });

  it('active un module, l’annonce et relit l’état', async () => {
    await ouvrir();
    const succes = spyOn(notifications, 'succes');

    bouton(ligne('Assistance par IA'), 'Activer')!.click();
    http.expectOne({ method: 'POST', url: urlApi('/api/etablissement/modules/ia-assistance/activation') }).flush(null);
    await attendre();
    http.expectOne(modules).flush(offerts.map((m) => (m.cle === 'ia-assistance' ? { ...m, actif: true } : m)));
    await stabiliser();

    expect(succes).toHaveBeenCalledWith('Modules mis à jour', '« Assistance par IA » est activé.');
    expect(bouton(ligne('Assistance par IA'), 'Désactiver')).toBeDefined();
  });

  it('désactive un module seulement après confirmation; annuler ne touche à rien', async () => {
    await ouvrir();
    const succes = spyOn(notifications, 'succes');

    bouton(ligne('Contenu éducatif'), 'Désactiver')!.click();
    fixture.detectChanges();
    expect(document.body.textContent).toContain('« Contenu éducatif » ne sera plus offert à votre établissement');
    bouton(document.body.querySelector('.actions')!, 'Annuler')!.click();
    fixture.detectChanges();
    http.expectNone({ method: 'POST' });

    bouton(ligne('Contenu éducatif'), 'Désactiver')!.click();
    fixture.detectChanges();
    const confirmer = Array.from(document.body.querySelectorAll('.actions button')).find(
      (b) => b.textContent?.trim() === 'Désactiver',
    ) as HTMLButtonElement;
    confirmer.click();
    http.expectOne({ method: 'POST', url: urlApi('/api/etablissement/modules/education/desactivation') }).flush(null);
    await attendre();
    http.expectOne(modules).flush(offerts.map((m) => (m.cle === 'education' ? { ...m, actif: false } : m)));
    await stabiliser();

    expect(succes).toHaveBeenCalledWith('Modules mis à jour', '« Contenu éducatif » est désactivé.');
    expect(ligne('Contenu éducatif').querySelector('.module__etat')?.textContent?.trim()).toBe('Inactif');
  });

  it('un refus du serveur n’annonce rien, mais l’état est relu', async () => {
    await ouvrir();
    const succes = spyOn(notifications, 'succes');

    bouton(ligne('Assistance par IA'), 'Activer')!.click();
    http
      .expectOne(urlApi('/api/etablissement/modules/ia-assistance/activation'))
      .flush({ detail: 'requiert' }, { status: 422, statusText: 'Unprocessable Entity' });
    await attendre();
    http.expectOne(modules).flush(offerts);
    await stabiliser();

    expect(succes).not.toHaveBeenCalled();
  });

  it('montre la clé d’un module que le catalogue ne nomme pas, et une liste vide si elle est refusée', async () => {
    fixture = TestBed.createComponent(SuperAdministration);
    fixture.detectChanges();
    http.expectOne(libelles).flush(null, { status: 403, statusText: 'Forbidden' });
    http.expectOne(modules).flush([{ cle: 'rapports', socle: false, actif: true, dependances: [] }]);
    http.expectOne(demandes).flush([]);
    http.expectOne(comptes).flush([]);
    await stabiliser();
    expect(ligne('rapports')).toBeDefined();

    bouton(ligne('rapports'), 'Désactiver')!.click();
    fixture.detectChanges();
    (Array.from(document.body.querySelectorAll('.actions button')).find(
      (b) => b.textContent?.trim() === 'Désactiver',
    ) as HTMLButtonElement).click();
    http.expectOne(urlApi('/api/etablissement/modules/rapports/desactivation')).flush(null);
    await attendre();
    http.expectOne(modules).flush(null, { status: 403, statusText: 'Forbidden' });
    await stabiliser();
    expect(page().querySelectorAll('li.module').length).toBe(0);
  });
});
