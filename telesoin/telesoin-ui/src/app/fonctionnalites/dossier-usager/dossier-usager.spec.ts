import { Component, input, output, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { ModulesOfferts } from '../../noyau/modules-offerts';
import { Echanges } from '../../partage/echanges';
import { GraphiqueTendance } from '../../partage/graphique-tendance';
import { Dossier } from '../../partage/modeles-dossier';
import { SuiviClinique } from '../../partage/suivi-clinique';
import { DossierUsager } from './dossier-usager';
import { FormulairesCliniques } from './formulaires-cliniques';
import { GestionDuSuivi } from './gestion-du-suivi';
import { PriseEnCharge } from './prise-en-charge';
import { ServiceDossier } from './service-dossier';

@Component({ selector: 'ts-suivi-clinique', template: '<h2>Interventions</h2>' })
class SuiviFactice {
  readonly identifiantUsager = input('');
  readonly vueProfessionnelle = input(false);
}

@Component({ selector: 'ts-formulaires-cliniques', template: '<h2>Formulaires cliniques</h2>' })
class FormulairesFactices {
  readonly identifiantUsager = input('');
}

@Component({ selector: 'ts-prise-en-charge', template: '<h2>Prise en charge</h2>' })
class PriseEnChargeFactice {
  readonly usager = input('');
}

@Component({ selector: 'ts-echanges', template: '<h2>Messagerie</h2>' })
class EchangesFactices {
  readonly identifiantUsager = input('');
  readonly avecRappels = input(true);
  readonly vueProfessionnelle = input(false);
}

@Component({ selector: 'ts-gestion-du-suivi', template: '<p class="gestion">{{ etatSuivi() }}</p>' })
class GestionFactice {
  readonly identifiant = input('');
  readonly etatSuivi = input('');
  readonly suiviModifie = output<void>();
}

@Component({ selector: 'ts-graphique-tendance', template: '<p class="graphique">{{ valeurs().length }}</p>' })
class GraphiqueFactice {
  readonly libelle = input('');
  readonly unite = input('');
  readonly valeurs = input<readonly unknown[]>([]);
  readonly borneInferieure = input<number | null>(null);
  readonly borneSuperieure = input<number | null>(null);
}

const DOSSIER: Dossier = {
  usager: 'u-1',
  etablissement: 'e-1',
  codeProtocole: 'IC-1',
  etatSuivi: 'ACTIF',
  activeA: '2026-11-01T12:00:00Z',
  joursDeSuivi: 30,
  versionSeuils: 2,
  adherence: { attendues: 10, satisfaites: 6, prisesNonTransmises: 3, nonPrises: 1, annulees: 0, tauxTransmissionPourcent: 60 },
  series: [
    {
      parametre: 'SPO2',
      libelle: 'Saturation',
      unite: '%',
      seuilApplicable: '≥ 92',
      points: [{ priseA: '2026-11-02T12:00:00Z', valeur: 95, transmiseEnDiffere: false }],
    },
    { parametre: 'POIDS', libelle: 'Poids', unite: 'kg', seuilApplicable: null, points: [] },
  ],
  alertes: [{ identifiant: 'a-1', niveau: 'VIGILANCE', etat: 'GENEREE', motif: 'Saturation basse', genereeA: '2026-11-03T12:00:00Z' }],
} as unknown as Dossier;

/** US-571 (maquette E07) : l'onglet « Notes et formulaires » — notes et formulaires d'abord, sans fil ni h1. */
describe('Onglet Notes et formulaires', () => {
  let modules: ReturnType<typeof signal<Record<string, boolean | null>>>;
  let roles: Set<string>;
  let service: {
    dossier: ReturnType<typeof signal<Dossier | null>>;
    enChargement: ReturnType<typeof signal<boolean>>;
    estIntrouvable: ReturnType<typeof signal<boolean>>;
    refus: ReturnType<typeof signal<string | null>>;
    charger: jasmine.Spy;
  };

  beforeEach(() => {
    modules = signal<Record<string, boolean | null>>({ telesurveillance: false, questionnaires: true, communication: true });
    roles = new Set(['ROLE_TS_INTERVENANT']);
    service = {
      dossier: signal<Dossier | null>(null),
      enChargement: signal(false),
      estIntrouvable: signal(false),
      refus: signal<string | null>(null),
      charger: jasmine.createSpy('charger').and.resolveTo(),
    };
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: ServiceDossier, useValue: service },
        {
          provide: ModulesOfferts,
          useValue: { charger: () => Promise.resolve(), aMontrer: (module: string) => modules()[module] ?? false },
        },
        {
          provide: ContexteUtilisateur,
          useValue: { possedeUnDes: (...demandes: string[]) => demandes.some((role) => roles.has(role)) },
        },
      ],
    });
    TestBed.overrideComponent(DossierUsager, {
      remove: { imports: [SuiviClinique, FormulairesCliniques, PriseEnCharge, Echanges, GestionDuSuivi, GraphiqueTendance] },
      add: {
        imports: [SuiviFactice, FormulairesFactices, PriseEnChargeFactice, EchangesFactices, GestionFactice, GraphiqueFactice],
      },
    });
  });

  function monter(): ComponentFixture<DossierUsager> {
    const fixture = TestBed.createComponent(DossierUsager);
    fixture.componentRef.setInput('identifiant', 'u-1');
    fixture.detectChanges();
    return fixture;
  }

  const titres = (page: HTMLElement): string[] =>
    [...page.querySelectorAll('h2')].map((titre) => titre.textContent?.trim() ?? '');

  it('soutien à domicile : le titre de l’onglet, puis les notes, les formulaires, la prise en charge et les échanges', () => {
    const page = monter().nativeElement as HTMLElement;

    expect(titres(page)).toEqual(['Notes et formulaires', 'Interventions', 'Formulaires cliniques', 'Prise en charge', 'Messagerie']);
    expect(page.textContent).toContain('Tout se relit ensuite dans la Chronologie.');
    expect(page.querySelector('h1, nav.fil, a[href$="/sante"], a[href$="/fiche"]'))
      .withContext('ni fil d’Ariane, ni h1, ni liens que portent le bandeau et les onglets').toBeNull();
    expect(service.charger).not.toHaveBeenCalled();
  });

  it('le pilotage ne remplit pas de formulaire; un module éteint retire sa partie', () => {
    roles = new Set(['ROLE_TS_PILOTAGE']);
    modules.set({ telesurveillance: false, questionnaires: true, communication: false });
    const page = monter().nativeElement as HTMLElement;

    expect(titres(page)).toEqual(['Notes et formulaires', 'Interventions', 'Prise en charge']);
  });

  it('télésurveillance offerte : lit le dossier de télésuivi, titré en h2, et le relit après une transition', () => {
    modules.set({ telesurveillance: true, questionnaires: true, communication: true });
    service.dossier.set(DOSSIER);
    const fixture = monter();
    const page = fixture.nativeElement as HTMLElement;

    expect(service.charger).toHaveBeenCalledOnceWith('u-1');
    expect(page.querySelector('h1')).toBeNull();
    expect(titres(page)).toContain('Dossier de télésuivi');
    expect(page.querySelector('.barre')?.getAttribute('aria-label')).toContain('6');
    expect([...page.querySelectorAll('.graphique')].map((graphique) => graphique.textContent)).toEqual(['1', '0']);
    expect(page.textContent).toContain('95 %');
    expect(page.textContent).toContain('— kg');

    fixture.debugElement.children
      .map((enfant) => enfant.componentInstance)
      .find((composant): composant is GestionFactice => composant instanceof GestionFactice)!
      .suiviModifie.emit();
    expect(service.charger).toHaveBeenCalledTimes(2);
  });

  it('télésurveillance offerte : chargement, refus et dossier introuvable se disent', () => {
    modules.set({ telesurveillance: true });
    service.enChargement.set(true);
    const fixture = monter();
    const page = fixture.nativeElement as HTMLElement;
    expect(page.querySelector('.squelette')).not.toBeNull();

    service.enChargement.set(false);
    service.refus.set('Hors de votre équipe.');
    fixture.detectChanges();
    expect(page.textContent).toContain('Hors de votre équipe.');

    service.refus.set(null);
    fixture.detectChanges();
    expect(page.textContent).toContain('Dossier introuvable');
  });

  it('sans adhésion à mesurer, le résumé reste vide', () => {
    modules.set({ telesurveillance: true });
    service.dossier.set({ ...DOSSIER, adherence: { ...DOSSIER.adherence, attendues: 0 } });
    const page = monter().nativeElement as HTMLElement;

    expect(page.querySelector('.barre')).toBeNull();
    const ecran = (TestBed.createComponent(DossierUsager).componentInstance as unknown) as { resumeAdherence(): string };
    service.dossier.set(null);
    expect(ecran.resumeAdherence()).toBe('');
  });
});
