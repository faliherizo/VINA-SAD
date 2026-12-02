import { ViewportScroller } from '@angular/common';
import { Component, input, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, provideRouter } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { DossierDeSante } from '../../partage/modeles-sante';
import { DossierSante } from '../dossier-sante/dossier-sante';
import { MedicationEnSad } from '../dossier-sante/medication-en-sad';
import { ServiceSante } from '../dossier-sante/service-sante';
import { PanneauInterpretation } from '../interpretation/panneau-interpretation';
import { OngletSante } from './onglet-sante';

@Component({
  selector: 'ts-dossier-sante',
  template: `<section id="volet-problemes"><h2 tabindex="-1">Problèmes de santé</h2></section>
    <p class="dossier">{{ identifiant() }} {{ peutEcrire() }}</p>`,
})
class DossierFactice {
  readonly identifiant = input('');
  readonly peutEcrire = input(false);
}

@Component({
  selector: 'ts-medication-en-sad',
  template: '<h2>Médication en SAD</h2><p class="medication">{{ usager() }} {{ peutConsigner() }}</p>',
})
class MedicationFactice {
  readonly usager = input('');
  readonly peutConsigner = input(false);
}

@Component({
  selector: 'ts-panneau-interpretation',
  template: '<p class="interpretation">{{ identifiant() }} {{ peutDemander() }} {{ peutStatuer() }} {{ peutRecueillir() }}</p>',
})
class InterpretationFactice {
  readonly identifiant = input('');
  readonly peutDemander = input(false);
  readonly peutStatuer = input(false);
  readonly peutRecueillir = input(false);
}

const TOUTES = [
  'dossier-sante.dossier.consulter',
  'dossier-sante.dossier.consigner',
  'telesurveillance.interpretations.consulter',
  'telesurveillance.interpretations.statuer',
  'telesurveillance.interpretations.demander',
];

/** US-571 (maquette E07) : l'onglet Santé — volets en sections désignées par ancre, médication, interprétation. */
describe('Onglet Santé de l’espace de l’usager', () => {
  let permissions: Set<string>;
  let roles: Set<string>;
  let dossier: ReturnType<typeof signal<DossierDeSante | null>>;
  let introuvable: ReturnType<typeof signal<boolean>>;
  let fragment: string | null;
  let defiler: jasmine.Spy;

  beforeEach(() => {
    permissions = new Set(TOUTES);
    roles = new Set(['ROLE_TS_INTERVENANT']);
    dossier = signal<DossierDeSante | null>({} as DossierDeSante);
    introuvable = signal(false);
    fragment = null;
    defiler = jasmine.createSpy('scrollToAnchor');
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        {
          provide: ContexteUtilisateur,
          useValue: {
            possedeLaPermission: (permission: string) => permissions.has(permission),
            possedeUnDes: (...demandes: string[]) => demandes.some((role) => roles.has(role)),
          },
        },
        { provide: ServiceSante, useValue: { dossier, estIntrouvable: introuvable } },
        { provide: ViewportScroller, useValue: { scrollToAnchor: defiler, setOffset: () => undefined } },
        { provide: ActivatedRoute, useFactory: () => ({ snapshot: { fragment } }) },
      ],
    });
    TestBed.overrideComponent(OngletSante, {
      remove: { imports: [DossierSante, MedicationEnSad, PanneauInterpretation] },
      add: { imports: [DossierFactice, MedicationFactice, InterpretationFactice] },
    });
  });

  function monter(): HTMLElement {
    const fixture = TestBed.createComponent(OngletSante);
    fixture.componentRef.setInput('identifiant', 'u-1');
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  function liens(page: HTMLElement): { texte: string; ancre: string }[] {
    return [...page.querySelectorAll('nav a')].map((lien) => ({
      texte: lien.textContent?.trim() ?? '',
      ancre: lien.getAttribute('href')?.split('#')[1] ?? '',
    }));
  }

  it('titre l’onglet, désigne chaque volet par son ancre, dans l’ordre de la maquette; aucune pièce jointe', () => {
    const page = monter();

    expect(page.querySelector('h2')?.textContent).toBe('Santé');
    expect(page.querySelector('.precision')?.textContent).toContain('Les pièces jointes sont à l\'onglet Documents.');
    expect(page.querySelector('nav')?.getAttribute('aria-label')).toBe('Volets du dossier de santé');
    expect(liens(page)).toEqual([
      { texte: 'Problèmes', ancre: 'volet-problemes' },
      { texte: 'Allergies', ancre: 'volet-allergies' },
      { texte: 'Profil médicamenteux', ancre: 'volet-medication' },
      { texte: 'Consultations', ancre: 'volet-consultations' },
      { texte: 'Chronologie et mesures', ancre: 'volet-chronologie' },
      { texte: 'Médication en SAD', ancre: 'medication-en-sad' },
      { texte: 'Aide à l\'interprétation', ancre: 'interpretation' },
    ]);
    expect(page.querySelector('ts-pieces-jointes')).toBeNull();
    expect(page.querySelector('.dossier')?.textContent).toBe('u-1 true');
    expect(page.querySelector('#medication-en-sad .medication')?.textContent).toBe('u-1 true');
    expect(page.querySelector('#interpretation .interpretation')?.textContent).toBe('u-1 true true true');
  });

  it('le pilotage lit sans consigner; sans dossier lu, seuls les liens des cartes qu’il peut lire', () => {
    permissions = new Set(['dossier-sante.dossier.consulter', 'telesurveillance.interpretations.consulter']);
    roles = new Set(['ROLE_TS_PILOTAGE']);
    dossier.set(null);
    const page = monter();

    expect(liens(page).map((lien) => lien.ancre)).toEqual(['medication-en-sad', 'interpretation']);
    expect(page.querySelector('.dossier')?.textContent).toBe('u-1 false');
    expect(page.querySelector('.interpretation')?.textContent).toBe('u-1 false false false');
  });

  it('un dossier introuvable, sans médication ni interprétation : aucun lien d’ancrage', () => {
    permissions = new Set();
    introuvable.set(true);
    const page = monter();

    expect(page.querySelector('nav')).toBeNull();
    expect(page.querySelector('#medication-en-sad')).toBeNull();
    expect(page.querySelector('#interpretation')).toBeNull();
  });

  it('un lien d’ancrage place le focus sur le titre du volet, le rendant focalisable au besoin', async () => {
    const page = monter();
    document.body.appendChild(page);
    const attendre = (): Promise<void> => new Promise((resolution) => setTimeout(resolution, 0));
    const lien = (ancre: string) => page.querySelector<HTMLAnchorElement>(`nav a[href$="#${ancre}"]`)!;

    lien('volet-problemes').click();
    await attendre();
    expect(document.activeElement?.textContent).toBe('Problèmes de santé');

    lien('medication-en-sad').click();
    await attendre();
    const titre = page.querySelector('#medication-en-sad h2')!;
    expect(titre.getAttribute('tabindex')).toBe('-1');
    expect(document.activeElement).toBe(titre);

    lien('volet-allergies').click();
    await attendre();
    expect(document.activeElement).withContext('un volet absent ne déplace pas le focus').toBe(titre);
    page.remove();
  });

  it('arrivé par un fragment, ramène au volet tant que la page grandit', async () => {
    fragment = 'interpretation';
    const fixture = TestBed.createComponent(OngletSante);
    fixture.componentRef.setInput('identifiant', 'u-1');
    fixture.detectChanges();
    await fixture.whenStable();
    await new Promise((resolution) => requestAnimationFrame(() => setTimeout(resolution, 0)));

    expect(defiler).toHaveBeenCalledWith('interpretation');
    fixture.destroy();
  });
});
