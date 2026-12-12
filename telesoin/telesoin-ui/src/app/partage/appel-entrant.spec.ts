import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Subject } from 'rxjs';

import { ContexteUtilisateur, Role } from '../noyau/contexte-utilisateur';
import { AppelEntrant } from './appel-entrant';
import { ServiceAppels, VueAppel } from './service-appels';
import { EtatTempsReel, ServiceTempsReel } from './service-temps-reel';

class TempsReelDouble {
  readonly etat = signal<EtatTempsReel>('ferme');
  readonly appelsRecus = new Subject<unknown>();
  readonly appels = this.appelsRecus.asObservable();
}

function appel(identifiant: string, changements: Partial<VueAppel> = {}): VueAppel {
  return {
    identifiant, usager: 'u1', nature: 'n1', libelleNature: 'Suivi', avecVideo: true, etat: 'EN_ATTENTE' as VueAppel['etat'],
    libelleEtat: 'En attente', ouvertPar: 'inf', ouvertA: '2026-12-01T10:00:00Z', termineA: null, participants: ['inf'],
    dureeSecondes: null, alerteLiee: null, enregistre: false, ...changements,
  };
}

/** Laisse s'écouler les suites de promesses sans dépendre des minuteries (l'horloge de Jasmine peut être installée). */
async function vider(): Promise<void> {
  for (let tour = 0; tour < 5; tour++) {
    await Promise.resolve();
  }
}

/** L'appel entrant sonne chez le correspondant : jamais décroché seul, jamais chez l'appelant, retiré quand il se clôt. */
describe('Appel entrant', () => {
  let tempsReel: TempsReelDouble;
  let appels: jasmine.SpyObj<ServiceAppels>;

  beforeEach(() => {
    tempsReel = new TempsReelDouble();
    appels = jasmine.createSpyObj<ServiceAppels>('ServiceAppels', ['appelsOuverts', 'rejoindre']);
    appels.appelsOuverts.and.resolveTo([]);
    appels.rejoindre.and.resolveTo(true);
    TestBed.configureTestingModule({
      providers: [
        { provide: ServiceTempsReel, useValue: tempsReel },
        { provide: ServiceAppels, useValue: appels },
      ],
    });
  });

  function connecter(roles: Role[], identifiant = 'p1'): void {
    TestBed.inject(ContexteUtilisateur).definir({
      identifiant, nomAffichage: 'Personne', etablissement: 'E1', nomEtablissement: 'Établissement', roles,
    });
  }

  async function monter(entrees: Record<string, unknown> = {}): Promise<ComponentFixture<AppelEntrant>> {
    const fixture = TestBed.createComponent(AppelEntrant);
    fixture.componentRef.setInput('identifiantUsager', 'u1');
    for (const [nom, valeur] of Object.entries(entrees)) {
      fixture.componentRef.setInput(nom, valeur);
    }
    fixture.detectChanges();
    await vider();
    fixture.detectChanges();
    return fixture;
  }

  function sonnerie(fixture: ComponentFixture<AppelEntrant>): HTMLElement | null {
    return (fixture.nativeElement as HTMLElement).querySelector('aside[role="alertdialog"]');
  }

  function recevoir(fixture: ComponentFixture<AppelEntrant>, evenement: unknown): void {
    tempsReel.appelsRecus.next(evenement);
    fixture.detectChanges();
  }

  function boutons(fixture: ComponentFixture<AppelEntrant>): string[] {
    return [...sonnerie(fixture)!.querySelectorAll('button')].map((b) => b.textContent?.trim() ?? '');
  }

  it('l’usager reçoit l’appel de son équipe : « Pas maintenant » ou « Répondre », jamais décroché seul', async () => {
    connecter(['ROLE_TS_USAGER'], 'u1');
    const fixture = await monter();
    expect(appels.appelsOuverts).toHaveBeenCalledWith('u1');
    expect(sonnerie(fixture)).toBeNull();
    recevoir(fixture, appel('a1'));
    expect(sonnerie(fixture)?.querySelector('strong')?.textContent).toBe('Appel vidéo de votre équipe de soins');
    expect(sonnerie(fixture)?.textContent).toContain('Suivi · cet appel ne sera pas enregistré.');
    expect(boutons(fixture)).toEqual(['Pas maintenant', 'Répondre']);
    expect(appels.rejoindre).not.toHaveBeenCalled();

    sonnerie(fixture)!.querySelectorAll('button')[1].click();
    await vider();
    fixture.detectChanges();
    expect(appels.rejoindre).toHaveBeenCalledWith('a1');
    expect(sonnerie(fixture)).toBeNull();
  });

  it('une intervenante sur le dossier : appel en cours, « Rejoindre »; un pilote le voit sans y être convié', async () => {
    connecter(['ROLE_TS_INTERVENANT']);
    let fixture = await monter({ vueProfessionnelle: true });
    recevoir(fixture, appel('a1', { avecVideo: false }));
    expect(sonnerie(fixture)?.querySelector('strong')?.textContent).toBe('Appel audio en cours sur ce dossier');
    expect(boutons(fixture)).toEqual(['Pas maintenant', 'Rejoindre']);
    fixture.destroy();

    connecter(['ROLE_TS_PILOTAGE']);
    fixture = await monter({ vueProfessionnelle: true });
    recevoir(fixture, appel('a1'));
    expect(sonnerie(fixture)?.querySelector('strong')?.textContent).toBe('Appel vidéo en cours sur ce dossier — vous n\'y participez pas');
    expect(boutons(fixture)).toEqual(['Masquer']);
  });

  it('ignorer écarte l’invitation sans annuler l’appel; elle ne revient pas, un autre appel si', async () => {
    connecter(['ROLE_TS_USAGER'], 'u1');
    const fixture = await monter();
    recevoir(fixture, appel('a1'));
    sonnerie(fixture)!.querySelector('button')!.click();
    fixture.detectChanges();
    expect(sonnerie(fixture)).toBeNull();
    expect(appels.rejoindre).not.toHaveBeenCalled();
    recevoir(fixture, appel('a1'));
    expect(sonnerie(fixture)).toBeNull();
    recevoir(fixture, appel('a2'));
    expect(sonnerie(fixture)).not.toBeNull();

    // Ignorer sans invitation affichée ne retient rien.
    const composant = fixture.componentInstance as unknown as { ignorer(): void };
    sonnerie(fixture)!.querySelector('button')!.click();
    composant.ignorer();
    fixture.detectChanges();
    expect(sonnerie(fixture)).toBeNull();
  });

  it('ne sonne pas chez celui qui est déjà dans l’appel, ni pour un événement sans identifiant', async () => {
    connecter(['ROLE_TS_INTERVENANT'], 'inf');
    const fixture = await monter({ vueProfessionnelle: true });
    recevoir(fixture, appel('a1', { participants: ['inf'] }));
    expect(sonnerie(fixture)).toBeNull();
    recevoir(fixture, { etat: 'EN_ATTENTE' });
    recevoir(fixture, null);
    expect(sonnerie(fixture)).toBeNull();
  });

  it('sans personne connectée, l’appel sonne quand même (aucun participant ne peut être soi)', async () => {
    const fixture = await monter();
    recevoir(fixture, appel('a1'));
    expect(sonnerie(fixture)).not.toBeNull();
  });

  it('se retire quand l’appel se clôt à distance; la clôture d’un autre appel ne la retire pas', async () => {
    connecter(['ROLE_TS_USAGER'], 'u1');
    const fixture = await monter();
    recevoir(fixture, appel('a1'));
    recevoir(fixture, appel('a9', { etat: 'TERMINE' as VueAppel['etat'] }));
    expect(sonnerie(fixture)).not.toBeNull();
    for (const etat of ['MANQUE', 'ANNULE', 'TERMINE', 'REFUSE']) {
      recevoir(fixture, appel('a1'));
      recevoir(fixture, appel('a1', { etat: etat as VueAppel['etat'] }));
      expect(sonnerie(fixture)).withContext(etat).toBeNull();
    }
  });

  it('un appel plus récent proposé n’est pas remplacé par un plus ancien; l’inverse, si', async () => {
    connecter(['ROLE_TS_USAGER'], 'u1');
    const fixture = await monter();
    recevoir(fixture, appel('recent', { ouvertA: '2026-12-01T10:05:00Z', libelleNature: 'Récent' }));
    recevoir(fixture, appel('ancien', { ouvertA: '2026-12-01T10:00:00Z', libelleNature: 'Ancien' }));
    expect(sonnerie(fixture)?.textContent).toContain('Récent');
    recevoir(fixture, appel('nouveau', { ouvertA: '2026-12-01T10:10:00Z', libelleNature: 'Nouveau' }));
    expect(sonnerie(fixture)?.textContent).toContain('Nouveau');
    // Le même appel, mis à jour, reste proposé.
    recevoir(fixture, appel('nouveau', { ouvertA: '2026-12-01T10:10:00Z', libelleNature: 'Nouveau, mis à jour' }));
    expect(sonnerie(fixture)?.textContent).toContain('Nouveau, mis à jour');
  });

  it('rattrape à l’ouverture le plus récent des appels déjà en train de sonner', async () => {
    connecter(['ROLE_TS_USAGER'], 'u1');
    appels.appelsOuverts.and.resolveTo([
      appel('ancien', { ouvertA: '2026-12-01T09:00:00Z', libelleNature: 'Ancien' }),
      appel('recent', { ouvertA: '2026-12-01T10:00:00Z', libelleNature: 'Récent' }),
    ]);
    const fixture = await monter();
    expect(sonnerie(fixture)?.textContent).toContain('Récent');
  });

  it('une fois la voie établie, rattrape toutes les quinze secondes, et cesse à la destruction', async () => {
    connecter(['ROLE_TS_USAGER'], 'u1');
    jasmine.clock().install();
    try {
      const fixture = await monter();
      expect(appels.appelsOuverts).toHaveBeenCalledTimes(1);
      jasmine.clock().tick(15_000);
      expect(appels.appelsOuverts).toHaveBeenCalledTimes(1);

      tempsReel.etat.set('ouvert');
      fixture.detectChanges();
      await vider();
      expect(appels.appelsOuverts).toHaveBeenCalledTimes(2);
      jasmine.clock().tick(15_000);
      expect(appels.appelsOuverts).toHaveBeenCalledTimes(3);

      fixture.destroy();
      jasmine.clock().tick(30_000);
      expect(appels.appelsOuverts).toHaveBeenCalledTimes(3);
    } finally {
      jasmine.clock().uninstall();
    }
  });

  it('sans usager désigné, rien n’est rattrapé', async () => {
    const fixture = TestBed.createComponent(AppelEntrant);
    fixture.componentRef.setInput('identifiantUsager', '');
    fixture.detectChanges();
    await vider();
    expect(appels.appelsOuverts).not.toHaveBeenCalled();
  });
});
