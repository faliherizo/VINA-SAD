import { ComponentFixture, TestBed } from '@angular/core/testing';

import { Localisateur, Releve, raisonSansPosition } from './localisateur';
import {
  EPAISSEUR_DU_TRAIT,
  PreuveDeLaVersion,
  SaisieDeLaPreuve,
  SaisieDeLaPreuveEncart,
  cheminDuTrace,
  pointeurTactile,
  preuveDepuis,
  saisieDeLaPreuveVide,
  segmentsDuChemin,
} from './preuves-de-confirmation';
import { MECANISMES_A_PREUVE, Preuve, mecanismesDeCorrection } from './service-services-rendus';
import { commeLApi } from '../../noyau/reponses-de-l-api.spec';

/**
 * Mécanismes de confirmation à preuve (critère 7.6, ADR-0103) : le tracé devient un chemin vectoriel borné, la
 * position n'est relevée qu'à la demande et son refus se consigne, l'appel se compose; la preuve se lit en clair.
 */
describe('Preuves de confirmation', () => {
  const TRACE = 'M 10 10 L 20 20 L 30 25 L 40 20 L 50 30 L 60 35';

  describe('fonctions', () => {
    it('ramène les traits au cadre de 300 × 150, en entiers bornés', () => {
      const chemin = cheminDuTrace([[{ x: 0, y: 0 }, { x: 600, y: 300 }, { x: 700, y: -5 }], [], [{ x: 301, y: 151 }]],
        600, 300);
      expect(chemin).toBe('M 0 0 L 300 150 L 300 0 M 151 76');
      expect(segmentsDuChemin(chemin)).toBe(2);
      expect(segmentsDuChemin('')).toBe(0);
      expect(cheminDuTrace([[{ x: 1, y: 1 }]], 0, 0)).toBe('M 300 150');
    });

    it('US-626 : le pointeur tactile se lit à « pointer: coarse », jamais supposé', () => {
      const media = (matches: boolean) => ({ matchMedia: (requete: string) =>
        ({ matches: matches && requete === '(pointer: coarse)' }) as MediaQueryList });
      expect(pointeurTactile(media(true))).toBeTrue();
      expect(pointeurTactile(media(false))).toBeFalse();
      expect(pointeurTactile(null)).toBeFalse();
      expect(pointeurTactile(undefined)).toBeFalse();
      expect(pointeurTactile({} as Window)).toBeFalse();
    });

    it('le refus de la permission se distingue de la position introuvable', () => {
      expect(raisonSansPosition(1)).toBe('PERMISSION_REFUSEE');
      expect(raisonSansPosition(2)).toBe('POSITION_INDISPONIBLE');
      expect(raisonSansPosition(3)).toBe('POSITION_INDISPONIBLE');
    });

    it('compose la preuve de chaque mécanisme, ou dit ce qui manque', () => {
      const saisie: SaisieDeLaPreuve = { ...saisieDeLaPreuveVide(), signataire: ' Louise ', trace: TRACE };
      expect(preuveDepuis('SIGNATURE_DE_L_USAGER', saisie))
        .toEqual({ signature: { signataire: 'Louise', qualite: 'USAGER', trace: TRACE } });
      expect(preuveDepuis('SIGNATURE_DE_L_USAGER', { ...saisie, moyen: 'NOM_TAPE', trace: '' }))
        .toEqual({ signature: { signataire: 'Louise', qualite: 'USAGER', trace: null } });
      expect(preuveDepuis('SIGNATURE_DE_L_USAGER', { ...saisie, trace: 'M 1 1 L 2 2' })).toContain('Faites tracer');
      expect(preuveDepuis('SIGNATURE_DE_L_USAGER', { ...saisie, signataire: ' ' })).toContain('nom de qui signe');
      expect(preuveDepuis('SIGNATURE_DE_L_USAGER', { ...saisie, moyen: 'SUR_PLACE', trace: '' }))
        .toEqual({ signature: { signataire: 'Louise', qualite: 'USAGER', trace: null, enveloppe: null } });
      expect(preuveDepuis('SIGNATURE_DE_L_USAGER', { ...saisie, moyen: 'SUR_PLACE', enveloppe: 'env-1' }))
        .toEqual({ signature: { signataire: 'Louise', qualite: 'USAGER', trace: null, enveloppe: 'env-1' } });

      expect(preuveDepuis('GEOLOCALISATION', saisieDeLaPreuveVide())).toContain('Relevez');
      expect(preuveDepuis('GEOLOCALISATION', { ...saisie, releve: { latitude: 46.8, longitude: -71.2, precisionMetres: 9 } }))
        .toEqual({ position: { latitude: 46.8, longitude: -71.2, precisionMetres: 9, indisponible: null } });
      expect(preuveDepuis('GEOLOCALISATION', { ...saisie, releve: { indisponible: 'PERMISSION_REFUSEE' } }))
        .toEqual({ position: { latitude: null, longitude: null, precisionMetres: null, indisponible: 'PERMISSION_REFUSEE' } });

      const appel = { ...saisieDeLaPreuveVide(), appeleLe: '2027-03-01T16:30', joint: 'OUI' as const,
        interlocuteur: ' Louise ', issue: ' Visite faite ' };
      expect(preuveDepuis('APPEL_DE_CONFIRMATION', appel))
        .toEqual({ appel: { appeleLe: '2027-03-01T16:30', joint: true, interlocuteur: 'Louise', issue: 'Visite faite' } });
      expect(preuveDepuis('APPEL_DE_CONFIRMATION', { ...appel, joint: 'NON' }))
        .toEqual({ appel: { appeleLe: '2027-03-01T16:30', joint: false, interlocuteur: null, issue: 'Visite faite' } });
      expect(preuveDepuis('APPEL_DE_CONFIRMATION', { ...appel, interlocuteur: ' ' }))
        .toEqual({ appel: { appeleLe: '2027-03-01T16:30', joint: true, interlocuteur: null, issue: 'Visite faite' } });
      expect(preuveDepuis('APPEL_DE_CONFIRMATION', { ...appel, joint: '' })).toContain('Dites quand');

      expect(preuveDepuis('PAR_L_INTERVENANT', saisie)).toBeNull();
      expect(preuveDepuis('', saisie)).toBeNull();
    });

    it('une correction se propose par les mécanismes sans preuve', () => {
      expect(mecanismesDeCorrection(['PAR_L_INTERVENANT', 'SIGNATURE_DE_L_USAGER', 'GEOLOCALISATION',
        'SAISIE_ADMINISTRATIVE', 'APPEL_DE_CONFIRMATION'])).toEqual(['PAR_L_INTERVENANT', 'SAISIE_ADMINISTRATIVE']);
      expect(MECANISMES_A_PREUVE.size).toBe(3);
    });
  });

  describe('saisie de la preuve', () => {
    let fixture: ComponentFixture<SaisieDeLaPreuveEncart>;
    let saisie: SaisieDeLaPreuve;
    let releve: Releve;

    function monter(mode: string): HTMLElement {
      saisie = saisieDeLaPreuveVide();
      TestBed.configureTestingModule({
        imports: [SaisieDeLaPreuveEncart],
        providers: [{ provide: Localisateur, useValue: { relever: () => Promise.resolve(releve) } }],
      });
      fixture = TestBed.createComponent(SaisieDeLaPreuveEncart);
      fixture.componentRef.setInput('mode', mode);
      fixture.componentRef.setInput('recapitulatif', 'Usager : Tremblay, Louise\nStatut : Réalisé');
      fixture.componentRef.setInput('saisie', saisie);
      fixture.detectChanges();
      return fixture.nativeElement as HTMLElement;
    }

    it('la signature sur place : offerte seulement si l’établissement la propose, avec son avis', async () => {
      const page = monter('SIGNATURE_DE_L_USAGER');
      expect(page.querySelector('input[value="SUR_PLACE"]')).toBeNull();
      fixture.componentRef.setInput('offreSurPlace', { fournisseur: 'vinasign', origine: 'https://signer.vinasign.essai' });
      fixture.componentRef.setInput('usager', 'Tremblay, Louise');
      fixture.detectChanges();
      page.querySelector<HTMLInputElement>('input[value="SUR_PLACE"]')!.click();
      fixture.detectChanges();
      await fixture.whenStable();
      fixture.detectChanges();
      expect(saisie.moyen).toBe('SUR_PLACE');
      expect(page.querySelector('canvas')).toBeNull();
      expect(page.textContent).toContain('jamais son texte');
      expect(page.textContent).not.toContain('au nom de l’usager');
      page.querySelector<HTMLInputElement>('input[value="REPRESENTANT"]')!.click();
      fixture.detectChanges();
      await fixture.whenStable();
      fixture.detectChanges();
      expect(page.textContent).toContain('Le représentant légal signe au nom de l’usager, Tremblay, Louise.');
    });

    function pointeur(zone: Element, type: string, x: number, y: number): void {
      zone.dispatchEvent(new PointerEvent(type, { clientX: x, clientY: y, pointerId: 1, bubbles: true }));
    }

    function tracerSixSegments(zone: HTMLCanvasElement): void {
      const cadre = zone.getBoundingClientRect();
      pointeur(zone, 'pointerdown', cadre.left + 5, cadre.top + 5);
      for (let pas = 1; pas <= 6; pas++) {
        pointeur(zone, 'pointermove', cadre.left + 5 + pas * 20, cadre.top + 5 + (pas % 2) * 20);
      }
      pointeur(zone, 'pointerup', cadre.left + 140, cadre.top + 30);
    }

    it('US-626 : au doigt, le pavé s’ouvre en « Tracer », en grand, trait épais; le nom tapé reste offert', async () => {
      spyOn(window, 'matchMedia').and.callFake((requete: string) =>
        ({ matches: requete === '(pointer: coarse)' }) as MediaQueryList);
      const page = monter('SIGNATURE_DE_L_USAGER');
      const zone = page.querySelector('canvas')!;
      expect(saisie.moyen).toBe('TRACE');
      expect(zone.classList).toContain('zone--tactile');
      expect(getComputedStyle(zone).touchAction).toBe('none');
      expect(page.querySelector('.paysage')?.textContent).toContain('tournez-le à l’horizontale');
      expect(page.querySelector('input[value="NOM_TAPE"]')).not.toBeNull();
      tracerSixSegments(zone);
      fixture.detectChanges();
      expect(zone.getContext('2d')!.lineWidth).toBe(EPAISSEUR_DU_TRAIT.doigt);
      expect(segmentsDuChemin(saisie.trace)).toBe(6);
    });

    it('US-626 : à la souris, le pavé garde sa taille et son trait, et les deux façons sont offertes', () => {
      spyOn(window, 'matchMedia').and.callFake(() => ({ matches: false }) as unknown as MediaQueryList);
      const page = monter('SIGNATURE_DE_L_USAGER');
      const zone = page.querySelector('canvas')!;
      expect(zone.classList).not.toContain('zone--tactile');
      expect(page.querySelector('.paysage')).toBeNull();
      expect(page.querySelector('input[value="TRACE"]')).not.toBeNull();
      expect(page.querySelector('input[value="NOM_TAPE"]')).not.toBeNull();
      tracerSixSegments(zone);
      expect(zone.getContext('2d')!.lineWidth).toBe(EPAISSEUR_DU_TRAIT.souris);
    });

    it('la signature : récapitulatif, tracé dans la zone, effacement, nom tapé en alternative', async () => {
      const page = monter('SIGNATURE_DE_L_USAGER');
      expect(page.querySelector('pre')?.textContent).toContain('Tremblay, Louise');
      const zone = page.querySelector('canvas')!;
      const cadre = zone.getBoundingClientRect();
      pointeur(zone, 'pointermove', cadre.left + 5, cadre.top + 5);
      pointeur(zone, 'pointerdown', cadre.left + 5, cadre.top + 5);
      for (let pas = 1; pas <= 6; pas++) {
        pointeur(zone, 'pointermove', cadre.left + 5 + pas * 20, cadre.top + 5 + (pas % 2) * 20);
      }
      pointeur(zone, 'pointerup', cadre.left + 140, cadre.top + 30);
      pointeur(zone, 'pointerleave', cadre.left + 140, cadre.top + 30);
      fixture.detectChanges();
      expect(segmentsDuChemin(saisie.trace)).toBe(6);
      expect(page.textContent).toContain('Signature tracée.');

      (Array.from(page.querySelectorAll('button')).find((bouton) => bouton.textContent?.includes('Effacer')))!.click();
      fixture.detectChanges();
      expect(saisie.trace).toBe('');
      expect(page.textContent).toContain('tracé trop court');

      const nomTape = page.querySelector<HTMLInputElement>('input[value="NOM_TAPE"]')!;
      nomTape.click();
      fixture.detectChanges();
      await fixture.whenStable();
      fixture.detectChanges();
      expect(saisie.moyen).toBe('NOM_TAPE');
      expect(page.querySelector('canvas')).toBeNull();
      expect(page.textContent).toContain('nom tapé');
    });

    it('la position : relevée à la demande après l’avis, ou refusée et consignée', async () => {
      const page = monter('GEOLOCALISATION');
      expect(page.textContent).toContain('ne le sont jamais');
      expect(page.textContent).toContain('Position non relevée.');
      releve = { latitude: 46.8, longitude: -71.2, precisionMetres: 12 };
      const [relever, refuser] = Array.from(page.querySelectorAll('button'));
      relever.click();
      await fixture.whenStable();
      fixture.detectChanges();
      expect(saisie.releve).toEqual(releve);
      expect(page.textContent).toContain('incertitude 12 m');

      refuser.click();
      fixture.detectChanges();
      expect(saisie.releve).toEqual({ indisponible: 'PERMISSION_REFUSEE' });
      expect(page.textContent).toContain('permission refusée');
    });

    it('l’appel : quand, joint, qui a répondu, et ce qu’il en ressort', async () => {
      const page = monter('APPEL_DE_CONFIRMATION');
      expect(page.querySelector('#preuve-interlocuteur')).toBeNull();
      page.querySelector<HTMLInputElement>('input[value="OUI"]')!.click();
      fixture.detectChanges();
      await fixture.whenStable();
      fixture.detectChanges();
      expect(page.querySelector('#preuve-interlocuteur')).not.toBeNull();
      expect(page.querySelector('#preuve-issue')).not.toBeNull();
    });
  });

  describe('localisateur', () => {
    const geolocalisation = navigator.geolocation;

    it('relève une fois, ou dit pourquoi il ne peut pas', async () => {
      const espion = spyOn(geolocalisation, 'getCurrentPosition').and.callFake((succes) =>
        succes({ coords: { latitude: 46.8, longitude: -71.2, accuracy: 12.4 } } as GeolocationPosition));
      expect(await new Localisateur().relever()).toEqual({ latitude: 46.8, longitude: -71.2, precisionMetres: 12 });
      espion.and.callFake((_succes, echec) => echec!({ code: 1 } as GeolocationPositionError));
      expect(await new Localisateur().relever()).toEqual({ indisponible: 'PERMISSION_REFUSEE' });
    });

    it('sans géolocalisation dans le navigateur : position indisponible', async () => {
      spyOnProperty(navigator, 'geolocation', 'get').and.returnValue(undefined as unknown as Geolocation);
      expect(await new Localisateur().relever()).toEqual({ indisponible: 'POSITION_INDISPONIBLE' });
    });
  });

  describe('preuve de la version', () => {
    beforeEach(() => TestBed.configureTestingModule({ imports: [PreuveDeLaVersion] }));

    function afficher(preuve: Preuve | null): string {
      const fixture = TestBed.createComponent(PreuveDeLaVersion);
      fixture.componentRef.setInput('preuve', preuve);
      fixture.detectChanges();
      return (fixture.nativeElement as HTMLElement).textContent ?? '';
    }

    it('la signature : signataire, tracé, sceau et récapitulatif', () => {
      const fixture = TestBed.createComponent(PreuveDeLaVersion);
      fixture.componentRef.setInput('preuve', { position: null, appel: null, signature: {
        signataire: 'Louise Tremblay', qualite: 'USAGER', trace: TRACE, recapitulatif: 'Usager : Tremblay, Louise',
        empreinte: 'a'.repeat(64), fournisseur: 'vinasign', horodate: true, scelleLe: '2027-03-02T15:00:00Z',
        integre: true } });
      fixture.detectChanges();
      const page = fixture.nativeElement as HTMLElement;
      expect(page.querySelector('path')?.getAttribute('d')).toBe(TRACE);
      expect(page.textContent).toContain('Signée par Louise Tremblay (l’usager), tracé manuscrit');
      expect(page.textContent).toContain('Sceau : VinaSign, horodaté par une autorité tierce');
      expect(page.textContent).toContain('récapitulatif intact');
    });

    it('la signature d’un représentant au nom tapé, altérée', () => {
      const texte = afficher({ position: null, appel: null, signature: { signataire: 'Marc', qualite: 'REPRESENTANT',
        trace: null, recapitulatif: 'x', empreinte: 'b'.repeat(64), fournisseur: 'interne', horodate: false,
        scelleLe: '2027-03-02T15:00:00Z', integre: false } });
      expect(texte).toContain('(son représentant), nom tapé');
      expect(texte).toContain('récapitulatif altéré');
      expect(texte).toContain('Sceau : signature authentifiée de Télésoin');
      expect(texte).not.toContain('enveloppe');
    });

    it('la signature sur place nomme l’enveloppe du fournisseur', () => {
      const texte = afficher({ position: null, appel: null, signature: { signataire: 'Louise Tremblay', qualite: 'USAGER',
        trace: null, recapitulatif: 'x', empreinte: 'c'.repeat(64), fournisseur: 'vinasign', horodate: true,
        scelleLe: '2027-03-02T15:00:00Z', integre: true, enveloppe: 'env-0001' } });
      expect(texte).toContain('Signé sur place dans une session VinaSign (enveloppe env-0001).');
      expect(texte).toContain('Signée par Louise Tremblay (l’usager), sur place dans VinaSign.');
    });

    it('la position : constat, distance, tolérance; sans mesure, sans distance', () => {
      expect(afficher({ signature: null, appel: null, position: { constat: 'DANS_LA_ZONE', distanceMetres: 100,
        toleranceMetres: 250 } })).toContain('Dans la zone du lieu de la prestation — environ 100 m (tolérance 250 m)');
      expect(afficher({ signature: null, appel: null, position: commeLApi({ constat: 'PERMISSION_REFUSEE', distanceMetres: null,
        toleranceMetres: 250 }) })).not.toContain('environ');
    });

    it('l’appel : joint ou non', () => {
      expect(afficher({ signature: null, position: null, appel: { appeleLe: '2027-03-01T16:30:00', joint: true,
        interlocuteur: 'Louise', issue: 'Visite faite' } })).toContain('joint : Louise');
      expect(afficher({ signature: null, position: null, appel: { appeleLe: '2027-03-01T16:30:00', joint: false,
        interlocuteur: null, issue: 'Boîte vocale' } })).toContain('personne n’a répondu');
      expect(afficher(null)).toBe('');
    });
  });
});
