import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Subject } from 'rxjs';

import { urlApi } from '../noyau/configuration';
import { Appel } from './appel';
import { PisteDistante, ServiceAppels, VueAppel } from './service-appels';
import { ServiceProfil } from './service-profil';
import { ServiceTempsReel } from './service-temps-reel';

/**
 * Lancement d'un appel (FONC-T03) : la nature vient du référentiel de l'établissement, et hors de
 * l'équipe seules les natures que l'attribut ouvre à l'usager sont offertes.
 */
describe('Appel — nature choisie dans le référentiel', () => {
  let fixture: ComponentFixture<Appel>;
  let http: HttpTestingController;
  let ouvrir: jasmine.Spy;
  let actualiser: jasmine.Spy;
  let chargerLesCorrespondants: jasmine.Spy;
  let appelCourant: ReturnType<typeof signal<VueAppel | null>>;
  let pistes: ReturnType<typeof signal<readonly PisteDistante[]>>;
  let annonces: Subject<unknown>;

  const adresse = urlApi('/api/referentiels/nature-d-appel');
  const natures = [
    { id: 'n-suivi', code: 'SUIVI_PROGRAMME', libelle: 'Suivi programmé', active: true, parent: null,
      attributs: { reserveeALEquipe: 'true' } },
    { id: 'n-demande', code: 'DEMANDE_DE_LUSAGER', libelle: 'Demande de l’usager', active: true, parent: null,
      attributs: { reserveeALEquipe: 'false' } },
    { id: 'n-sans', code: 'SANS_ATTRIBUT', libelle: 'Sans attribut', active: true, parent: null },
  ];

  function racine(): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function options(): string[] {
    return Array.from(racine().querySelector('select')!.options).map((option) => option.textContent!.trim());
  }

  function bouton(nom: string): HTMLButtonElement {
    return Array.from(racine().querySelectorAll('button')).find((b) => b.textContent!.trim() === nom)!;
  }

  async function monter(parLEquipe: boolean, reponse: object[] = natures): Promise<void> {
    fixture.componentRef.setInput('identifiantUsager', 'usager-1');
    fixture.componentRef.setInput('parLEquipe', parLEquipe);
    fixture.detectChanges();
    http.expectOne(adresse).flush(reponse);
    await fixture.whenStable();
    fixture.detectChanges();
  }

  beforeEach(() => {
    ouvrir = jasmine.createSpy('ouvrir').and.resolveTo(true);
    actualiser = jasmine.createSpy('actualiser');
    chargerLesCorrespondants = jasmine.createSpy('chargerLesCorrespondants').and.resolveTo();
    appelCourant = signal<VueAppel | null>(null);
    pistes = signal<readonly PisteDistante[]>([]);
    annonces = new Subject<unknown>();
    const service: Partial<ServiceAppels> = {
      appel: appelCourant,
      correspondants: signal([]),
      connexionEnCours: signal(false),
      pistesDistantes: pistes,
      microphone: signal(true),
      camera: signal(true),
      chargerLesCorrespondants,
      actualiser,
      ouvrir,
    };
    TestBed.configureTestingModule({
      imports: [Appel],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ServiceAppels, useValue: service },
        { provide: ServiceTempsReel, useValue: { appels: annonces } },
        { provide: ServiceProfil, useValue: {} },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Appel);
  });

  afterEach(() => {
    fixture.destroy();
    http.verify();
  });

  it('offre toutes les natures à l’équipe et ouvre l’appel avec l’identifiant choisi', async () => {
    await monter(true);

    expect(options()).toEqual(['Suivi programmé', 'Demande de l’usager', 'Sans attribut']);
    expect(racine().querySelector('label')!.textContent).toContain('Nature de l\'appel');

    bouton('Appel vidéo').click();
    expect(ouvrir).toHaveBeenCalledWith('usager-1', 'n-suivi', true);
  });

  it('n’offre à l’usager que les natures que l’attribut lui ouvre — jamais une nature sans attribut', async () => {
    await monter(false);

    expect(options()).toEqual(['Demande de l’usager']);
    bouton('Appel audio').click();
    expect(ouvrir).toHaveBeenCalledWith('usager-1', 'n-demande', false);
  });

  it('n’appelle pas sans nature à choisir', async () => {
    await monter(false, [natures[0]]);

    expect(options()).toEqual([]);
    expect(bouton('Appel vidéo').disabled).toBeTrue();
    // Le bouton désactivé ne suffit pas : l'action elle-même refuse de partir sans nature.
    await (fixture.componentInstance as unknown as { appeler(video: boolean): Promise<void> }).appeler(true);
    expect(ouvrir).not.toHaveBeenCalled();
  });

  it('suit les annonces du serveur et relit la présence à intervalle, jusqu’à sa destruction', async () => {
    jasmine.clock().install();
    try {
      await monter(true);
      const vue = { identifiant: 'appel-1' } as VueAppel;
      annonces.next(vue);
      expect(actualiser).toHaveBeenCalledWith(vue);

      const lectures = chargerLesCorrespondants.calls.count();
      jasmine.clock().tick(30_000);
      expect(chargerLesCorrespondants.calls.count()).toBe(lectures + 1);

      fixture.destroy();
      jasmine.clock().tick(60_000);
      expect(chargerLesCorrespondants.calls.count())
        .withContext('une navigation ne laisse pas une requête toutes les trente secondes')
        .toBe(lectures + 1);
    } finally {
      jasmine.clock().uninstall();
    }
  });

  it('rattache les pistes à la scène, et masque celles qui n’ont rien à montrer', async () => {
    await monter(true);
    appelCourant.set({ identifiant: 'appel-1', libelleNature: 'Suivi programmé', libelleEtat: 'En cours',
      etat: 'EN_COURS', avecVideo: true } as VueAppel);
    fixture.detectChanges();
    const audio = document.createElement('audio');
    const video = document.createElement('video');
    pistes.set([
      { participant: 'p', element: audio, estVideo: false },
      { participant: 'p', element: video, estVideo: true },
    ]);
    fixture.detectChanges();
    await fixture.whenStable();

    const scene = racine().querySelector('.appel__scene')!;
    expect(scene.contains(audio)).toBeTrue();
    expect(scene.contains(video)).toBeTrue();
    expect(audio.style.display).toBe('none');
    expect(video.getAttribute('playsinline')).toBe('true');
  });

  it('tient une vidéo distante dans la largeur de la scène, même plus étroite que sa taille native', async () => {
    await monter(true);
    appelCourant.set({ identifiant: 'appel-1', libelleNature: 'Suivi programmé', libelleEtat: 'En cours',
      etat: 'EN_COURS', avecVideo: true } as VueAppel);
    fixture.detectChanges();
    document.body.appendChild(fixture.nativeElement);
    const video = document.createElement('video');
    video.width = 640;
    pistes.set([{ participant: 'p', element: video, estVideo: true }]);
    fixture.detectChanges();
    await fixture.whenStable();

    try {
      const scene = racine().querySelector<HTMLElement>('.appel__scene')!;
      scene.style.width = '200px';
      expect(video.getBoundingClientRect().width).toBeLessThanOrEqual(scene.getBoundingClientRect().width);
    } finally {
      fixture.nativeElement.remove();
    }
  });

  it('résume un nom en deux initiales, à défaut de photo', async () => {
    await monter(true);
    const initiales = (fixture.componentInstance as unknown as { initiales(nom: string): string }).initiales;

    expect(initiales('julie.tremblay')).toBe('JT');
    expect(initiales('Docteur Jean Gagnon')).toBe('DJ');
  });

  it('ne lit aucune présence tant qu’aucun usager n’est désigné', async () => {
    fixture.componentRef.setInput('identifiantUsager', '');
    fixture.detectChanges();
    http.expectOne(adresse).flush(natures);
    await fixture.whenStable();

    expect(chargerLesCorrespondants).not.toHaveBeenCalled();
  });
});
