import { DOCUMENT } from '@angular/common';
import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, RouterStateSnapshot } from '@angular/router';

import { gardeDesSaisiesProtegees } from './garde-des-saisies-protegees';
import { SaisieProtegee } from './saisie-protegee';
import { SaisiesProtegees } from './saisies-protegees';

/** Prévention de la perte de données à la sortie d'un écran (Devis 4.5, ADR-0057). */
describe('Saisies protégées', () => {
  let protegees: SaisiesProtegees;

  const saisie = (modifiee: boolean, quitter: boolean): SaisieProtegee & { demandes: number } => {
    const espion = {
      demandes: 0,
      aDesModificationsNonEnregistrees: () => modifiee,
      confirmerLaSortie: () => {
        espion.demandes++;
        return Promise.resolve(quitter);
      },
    };
    return espion;
  };

  // Une fenêtre factice : Karma écoute « beforeunload » sur la vraie, et y verrait un rechargement.
  const fenetre = new EventTarget();

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [{ provide: DOCUMENT, useValue: { defaultView: fenetre } }] });
    protegees = TestBed.inject(SaisiesProtegees);
  });

  it('laisse partir sans rien demander quand tout est enregistré', async () => {
    const enregistree = saisie(false, false);
    protegees.proteger(enregistree);

    expect(protegees['resteAEnregistrer']()).toBeFalse();
    expect(await protegees.confirmerLaSortie()).toBeTrue();
    expect(enregistree.demandes).toBe(0);
  });

  it('demande à chaque saisie non enregistrée; la première qui retient, retient', async () => {
    const retient = saisie(true, false);
    const lever = protegees.proteger(retient);

    expect(protegees['resteAEnregistrer']()).toBeTrue();
    expect(await protegees.confirmerLaSortie()).toBeFalse();
    lever();
    const laisse = saisie(true, true);
    protegees.proteger(laisse);
    expect(await protegees.confirmerLaSortie()).toBeTrue();
    expect(laisse.demandes).toBe(1);
  });

  it('la garde de route s’en remet aux saisies protégées', async () => {
    protegees.proteger(saisie(true, false));
    const issue = TestBed.runInInjectionContext(() => gardeDesSaisiesProtegees({}, {} as ActivatedRouteSnapshot,
      {} as RouterStateSnapshot, {} as RouterStateSnapshot));
    expect(await (issue as Promise<boolean>)).toBeFalse();
  });

  it('fait avertir le navigateur à la fermeture de l’onglet, seulement s’il reste à enregistrer', () => {
    const lever = protegees.proteger(saisie(true, false));
    const retenue = new Event('beforeunload', { cancelable: true });
    fenetre.dispatchEvent(retenue);
    expect(retenue.defaultPrevented).toBeTrue();

    lever();
    const libre = new Event('beforeunload', { cancelable: true });
    fenetre.dispatchEvent(libre);
    expect(libre.defaultPrevented).toBeFalse();

    // La fenêtre est rendue quand l'injecteur disparaît : l'écoute ne lui survit pas.
    TestBed.resetTestingModule();
    const apres = new Event('beforeunload', { cancelable: true });
    fenetre.dispatchEvent(apres);
    expect(apres.defaultPrevented).toBeFalse();
  });
});
