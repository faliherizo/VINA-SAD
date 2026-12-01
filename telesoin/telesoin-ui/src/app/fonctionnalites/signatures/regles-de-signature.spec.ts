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
    saisie: { type: string; declinaison: string; enVigueurLe: string; signatureRequise: boolean;
      etapes: { cle: number; nature: string; groupe: string; signaturesRequises: number }[]; motif: string };
    erreur: () => string | null;
    annonce: () => string;
    publier(): Promise<void>;
    ajouter(): void;
    retirer(rang: number): void;
    deplacer(rang: number, sens: -1 | 1): void;
  };
  const adresse = urlApi('/api/signatures/regles');
  const regles: VueDesRegles = {
    aujourdHui: '2026-11-19',
    types: [
      { code: 'fiche-de-formulaire', libelle: 'Fiche de formulaire clinique', enVigueur: null, versions: [] },
      { code: 'version-de-plan', libelle: 'Version de plan', enVigueur: null, versions: [{
        version: 1, enVigueurLe: '2026-12-01', signatureRequise: true, cosignataire: { code: 'P', libelle: 'Pilotage' },
        approbateur: null, publication: { par: 'admin', le: '2026-11-19T15:00:00Z', leLocal: '2026-11-19 10:00',
          motif: 'Stages' } }],
      declinaisons: [
        { code: 'psi', libelle: 'Plan de services individualisé (PSI)', active: true, versions: [],
          enVigueur: { version: 1, enVigueurLe: '2026-11-19', signatureRequise: true, cosignataire: null,
            approbateur: null, publication: null, declinaison: 'psi', etapes: [
              { rang: 1, nature: 'COSIGNATURE', groupe: { nature: 'ROLE', code: 'P', libelle: 'Pilotage' },
                signaturesRequises: 2 },
              { rang: 2, nature: 'APPROBATION', groupe: { nature: 'EQUIPE', code: 'e1', libelle: 'Équipe de soins' },
                signaturesRequises: 1 }] } },
        { code: 'pi', libelle: 'Plan d’intervention (PI)', active: true, versions: [], enVigueur: null },
        { code: 'vieux', libelle: 'Ancien plan', active: false, versions: [], enVigueur: null },
      ] },
    ],
    roles: [{ code: 'P', libelle: 'Pilotage' }],
    equipes: [{ code: 'e1', libelle: 'Équipe de soins' }],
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

  it('montre la matrice : une case par type de plan, son circuit, et les types inactifs dits tels (ADR-0173)', async () => {
    await creer();
    expect(texte()).toContain('Règle générale (tout le type)');
    expect(texte()).toContain('Plan de services individualisé (PSI)');
    expect(texte()).toContain('circuit : 1. Cosignature — Pilotage ×2; 2. Approbation — Équipe de soins ×1');
    expect(texte()).toContain('Aucune règle propre : la règle générale s’applique.');
    expect(texte()).toContain('Ancien plan (type inactif)');
    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('#regle-case')).toBeNull();
    const type = element.querySelector('#regle-type') as HTMLSelectElement;
    type.value = 'version-de-plan';
    type.dispatchEvent(new Event('change'));
    await stabiliser();
    const options = [...element.querySelectorAll('#regle-case option')].map((option) => option.textContent?.trim());
    expect(options).toEqual(['Règle générale (tout le type)', 'Plan de services individualisé (PSI)',
      'Plan d’intervention (PI)']);
  });

  it('ajoute, déplace et retire des étapes, en l’annonçant; au plus dix', async () => {
    await creer();
    ecran.ajouter();
    ecran.ajouter();
    expect(ecran.annonce()).toBe('Étape 2 ajoutée.');
    ecran.saisie.etapes[0].groupe = 'ROLE:P';
    ecran.deplacer(0, 1);
    expect(ecran.saisie.etapes[1].groupe).toBe('ROLE:P');
    expect(ecran.annonce()).toBe('Étape déplacée au rang 2.');
    ecran.deplacer(1, 1);
    ecran.deplacer(0, -1);
    expect(ecran.saisie.etapes[1].groupe).toBe('ROLE:P');
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('[aria-label="Monter l’étape 2"]')).not.toBeNull();
    expect(element.querySelector('[aria-label="Retirer l’étape 1"]')).not.toBeNull();
    ecran.retirer(0);
    expect(ecran.saisie.etapes.length).toBe(1);
    expect(ecran.annonce()).toBe('Étape 1 retirée.');
    for (let fois = 0; fois < 12; fois++) {
      ecran.ajouter();
    }
    expect(ecran.saisie.etapes.length).toBe(10);
  });

  it('vérifie chaque étape avant de publier', async () => {
    await creer();
    ecran.saisie.motif = 'm';
    ecran.ajouter();
    await ecran.publier();
    expect(ecran.erreur()).toBe('Choisissez le rôle ou l’équipe de l’étape 1.');
    ecran.saisie.etapes[0].groupe = 'EQUIPE:e1';
    ecran.saisie.etapes[0].signaturesRequises = 11;
    await ecran.publier();
    expect(ecran.erreur()).toContain('L’étape 1 attend de 1 à 10 signatures');
    ecran.saisie.etapes[0].signaturesRequises = 1.5;
    await ecran.publier();
    expect(ecran.erreur()).toContain('L’étape 1 attend');
    ecran.saisie.etapes = Array.from({ length: 11 }, (_, cle) => ({ cle, nature: 'COSIGNATURE', groupe: 'ROLE:P',
      signaturesRequises: 1 }));
    await ecran.publier();
    expect(ecran.erreur()).toBe('Un circuit compte au plus 10 étapes.');
  });

  it('publie un circuit pour un type de plan', async () => {
    await creer();
    ecran.saisie.type = 'version-de-plan';
    ecran.saisie.declinaison = 'psi';
    ecran.ajouter();
    ecran.ajouter();
    ecran.saisie.etapes[0].groupe = 'ROLE:P';
    ecran.saisie.etapes[0].signaturesRequises = 2;
    ecran.saisie.etapes[1].nature = 'APPROBATION';
    ecran.saisie.etapes[1].groupe = 'EQUIPE:e1';
    ecran.saisie.motif = 'Matrice PSI';
    const publiee = ecran.publier();
    const requete = serveur.expectOne(adresse);
    expect(requete.request.body).toEqual({ type: 'version-de-plan', declinaison: 'psi', enVigueurLe: '2026-11-19',
      signatureRequise: true, motif: 'Matrice PSI', etapes: [
        { nature: 'COSIGNATURE', groupe: 'ROLE', code: 'P', signaturesRequises: 2 },
        { nature: 'APPROBATION', groupe: 'EQUIPE', code: 'e1', signaturesRequises: 1 }] });
    requete.flush(regles);
    await publiee;
    expect(ecran.saisie.declinaison).toBe('*');
    expect(ecran.saisie.etapes).toEqual([]);
  });

  it('vérifie la saisie avant de publier', async () => {
    await creer();
    ecran.saisie.enVigueurLe = '';
    await ecran.publier();
    expect(ecran.erreur()).toContain('date d’entrée en vigueur');
    ecran.saisie.enVigueurLe = '2026-11-20';
    ecran.saisie.signatureRequise = false;
    ecran.ajouter();
    await ecran.publier();
    expect(ecran.erreur()).toContain('cochez « Signature de l’auteur requise »');
    ecran.saisie.signatureRequise = true;
    ecran.saisie.etapes = [];
    await ecran.publier();
    expect(ecran.erreur()).toContain('motif');
  });

  it('publie, puis repart d’une saisie vierge; un refus du serveur garde la saisie', async () => {
    await creer();
    ecran.ajouter();
    ecran.saisie.etapes[0].nature = 'APPROBATION';
    ecran.saisie.etapes[0].groupe = 'ROLE:P';
    ecran.saisie.motif = ' Approbation ';
    const refusee = ecran.publier();
    serveur.expectOne(adresse).flush({}, { status: 422, statusText: 'Refus' });
    await refusee;
    expect(ecran.saisie.motif).toBe(' Approbation ');

    const publiee = ecran.publier();
    const requete = serveur.expectOne(adresse);
    expect(requete.request.body).toEqual({ type: 'fiche-de-formulaire', declinaison: null, enVigueurLe: '2026-11-19',
      signatureRequise: true, etapes: [{ nature: 'APPROBATION', groupe: 'ROLE', code: 'P', signaturesRequises: 1 }],
      motif: 'Approbation' });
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
