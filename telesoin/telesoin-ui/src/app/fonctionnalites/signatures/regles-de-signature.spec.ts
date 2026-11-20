import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { VueDesRegles } from '../../partage/service-signatures';
import { ReglesDeSignature } from './regles-de-signature';

/** Règles de signature de l'établissement (critère 4.8, ADR-0041). */
describe('Règles de signature', () => {
  let fixture: ComponentFixture<ReglesDeSignature>;
  let serveur: HttpTestingController;
  let notifications: Notifications;
  let ecran: {
    saisie: { type: string; enVigueurLe: string; signatureRequise: boolean; roleCosignataire: string;
      roleApprobateur: string; motif: string };
    erreur: () => string | null;
    publier(): Promise<void>;
  };
  const adresse = urlApi('/api/signatures/regles');
  const regles: VueDesRegles = {
    aujourdHui: '2026-11-19',
    types: [
      { code: 'fiche-de-formulaire', libelle: 'Fiche de formulaire clinique', enVigueur: null, versions: [] },
      { code: 'version-de-plan', libelle: 'Version de plan', enVigueur: null, versions: [{
        version: 1, enVigueurLe: '2026-12-01', signatureRequise: true, cosignataire: { code: 'P', libelle: 'Pilotage' },
        approbateur: null, publication: { par: 'admin', le: '2026-11-19T15:00:00Z', leLocal: '2026-11-19 10:00',
          motif: 'Stages' } }] },
    ],
    roles: [{ code: 'P', libelle: 'Pilotage' }],
  };

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  async function creer(panne = false): Promise<void> {
    TestBed.configureTestingModule({ imports: [ReglesDeSignature],
      providers: [provideHttpClient(), provideHttpClientTesting()] });
    serveur = TestBed.inject(HttpTestingController);
    notifications = TestBed.inject(Notifications);
    spyOn(notifications, 'succes');
    fixture = TestBed.createComponent(ReglesDeSignature);
    ecran = fixture.componentInstance as never;
    fixture.detectChanges();
    const requete = serveur.expectOne(adresse);
    if (panne) {
      requete.error(new ProgressEvent('panne'));
    } else {
      requete.flush(regles);
    }
    await stabiliser();
  }

  afterEach(() => serveur.verify());

  it('montre chaque type, sa règle en vigueur et ses versions datées', async () => {
    await creer();
    expect(texte()).toContain('Aucune règle : la signature est possible');
    expect(texte()).toContain('Version 1, en vigueur le 2026-12-01');
    expect(texte()).toContain('Publiée par admin le 2026-11-19 10:00 : Stages');
    expect(ecran.saisie.type).toBe('fiche-de-formulaire');
    expect(ecran.saisie.enVigueurLe).toBe('2026-11-19');
  });

  it('vérifie la saisie avant de publier', async () => {
    await creer();
    ecran.saisie.enVigueurLe = '';
    await ecran.publier();
    expect(ecran.erreur()).toContain('date d’entrée en vigueur');
    ecran.saisie.enVigueurLe = '2026-11-20';
    ecran.saisie.signatureRequise = false;
    ecran.saisie.roleApprobateur = 'P';
    await ecran.publier();
    expect(ecran.erreur()).toContain('cochez « Signature de l’auteur requise »');
    ecran.saisie.signatureRequise = true;
    await ecran.publier();
    expect(ecran.erreur()).toContain('motif');
  });

  it('publie, puis repart d’une saisie vierge; un refus du serveur garde la saisie', async () => {
    await creer();
    ecran.saisie.roleApprobateur = 'P';
    ecran.saisie.motif = ' Approbation ';
    const refusee = ecran.publier();
    serveur.expectOne(adresse).flush({}, { status: 422, statusText: 'Refus' });
    await refusee;
    expect(ecran.saisie.motif).toBe(' Approbation ');

    const publiee = ecran.publier();
    const requete = serveur.expectOne(adresse);
    expect(requete.request.body).toEqual({ type: 'fiche-de-formulaire', enVigueurLe: '2026-11-19',
      signatureRequise: true, roleCosignataire: null, roleApprobateur: 'P', motif: 'Approbation' });
    requete.flush(regles);
    await publiee;
    expect(notifications.succes).toHaveBeenCalled();
    expect(ecran.saisie.motif).toBe('');
    expect(ecran.erreur()).toBeNull();
  });

  it('en panne : le dit', async () => {
    await creer(true);
    expect(texte()).toContain('n’ont pas pu être lues');
  });
});
