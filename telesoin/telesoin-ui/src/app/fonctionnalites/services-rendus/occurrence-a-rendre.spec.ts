import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component, input, output } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { AppelsDeLOccurrenceEncart, HeuresDeLAppel } from './appels-de-l-occurrence';
import { ConsultationsDeLOccurrenceEncart } from './consultations-de-l-occurrence';
import { FenetreDeSignatureSurPlace } from './fenetre-de-signature-sur-place';
import { OccurrenceARendreEcran } from './occurrence-a-rendre';
import { OccurrenceARendre, ServiceRendu, SessionSurPlace, Version } from './service-services-rendus';

/** Les appels de l'occurrence, que leur essai propre couvre : ici, seulement les heures qu'ils rendent. */
@Component({ selector: 'ts-appels-de-l-occurrence', template: '' })
class AppelsDoublure {
  readonly occurrence = input.required<string>();
  readonly heures = output<HeuresDeLAppel>();
}

/** La fenêtre de VinaSign, que son essai propre couvre : ici, seulement l'enveloppe qu'elle rend. */
@Component({ selector: 'ts-fenetre-de-signature-sur-place', template: '' })
class FenetreSurPlaceDoublure {
  readonly session = input.required<SessionSurPlace>();
  readonly signataire = input.required<string>();
  readonly signee = output<string>();
  readonly abandonnee = output<string>();
}

@Component({ selector: 'ts-consultations-de-l-occurrence', template: '' })
class ConsultationsDoublure {
  readonly occurrence = input.required<string>();
}

/**
 * Le service rendu d'une occurrence (critères 7.1 à 7.6, ADR-0043), écran seul (`/agenda/occurrences/:o/service-rendu`)
 * ou panneau de la page Services rendus (US-577) : ce qui était prévu, confirmer selon le mécanisme offert, motif
 * exigé selon la nature, preuve, versions et leur décision, correction proposée puis tranchée.
 */
describe('Service rendu d’une occurrence', () => {
  let fixture: ComponentFixture<OccurrenceARendreEcran>;
  let http: HttpTestingController;
  let modifications: string[];
  const URL = urlApi('/api/services-rendus/occurrences/o1');
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  function version(autres: Partial<Version> = {}): Version {
    return {
      numero: 1, situation: 'EN_VIGUEUR', statut: { id: 'r', libelle: 'Réalisé' }, nature: 'REALISE',
      service: { id: 's1', libelle: 'Aide à domicile' }, debut: '2027-03-02T09:00:00', fin: '2027-03-02T10:00:00',
      dureeMinutes: 60, lieu: 'Domicile', taches: [{ id: 't1', libelle: 'Bain' }], motif: null, precision: null,
      auteur: 'inf.tremblay', le: '2027-03-02T10:05:00', mecanisme: 'PAR_L_INTERVENANT', provenance: null,
      motifDeCorrection: null, decision: null, ...autres,
    };
  }

  function occurrence(autres: Partial<OccurrenceARendre> = {}): OccurrenceARendre {
    return {
      occurrence: 'o1', jour: '2027-03-02', debut: '2027-03-02T09:00:00', fin: '2027-03-02T10:00:00',
      usager: 'Boucher, Sophie', equipe: 'SAD Est', service: { id: 's1', libelle: 'Aide à domicile' }, lieu: 'Domicile',
      dureeMinutes: 60, annulee: false, intervenants: ['inf.tremblay'],
      mecanismes: ['PAR_L_INTERVENANT', 'SAISIE_ADMINISTRATIVE', 'SIGNATURE_DE_L_USAGER'], peutProposer: true,
      peutApprouver: true, serviceRendu: null, ecarts: [{ nature: 'NON_CONFIRME', libelle: 'Non confirmé' }],
      choix: {
        statuts: [
          { id: 'r', libelle: 'Réalisé', nature: 'REALISE' },
          { id: 'n', libelle: 'Non réalisé', nature: 'NON_REALISE' },
          { id: 'a', libelle: 'Autre', nature: null },
        ],
        motifs: [{ id: 'm1', libelle: 'Usager absent', precisionExigee: true }, { id: 'm2', libelle: 'Météo', precisionExigee: false }],
        taches: [{ id: 't1', libelle: 'Bain' }, { id: 't2', libelle: 'Repas' }],
        services: [{ id: 's1', libelle: 'Aide à domicile' }],
        naturesAJustifier: ['NON_REALISE'],
        modesDeRealisation: [{ id: 'md1', libelle: 'En présence, au domicile de l’usager' },
          { id: 'md2', libelle: 'En visioconférence' }],
      },
      ...autres,
    };
  }

  function rendu(autres: Partial<ServiceRendu> = {}): ServiceRendu {
    return { identifiant: 'sr1', occurrence: 'o1', versions: [version()], correctionEnAttente: null, ...autres };
  }

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function creer(integree = false): void {
    TestBed.configureTestingModule({
      imports: [OccurrenceARendreEcran],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    TestBed.overrideComponent(OccurrenceARendreEcran, {
      remove: { imports: [AppelsDeLOccurrenceEncart, ConsultationsDeLOccurrenceEncart, FenetreDeSignatureSurPlace] },
      add: { imports: [AppelsDoublure, ConsultationsDoublure, FenetreSurPlaceDoublure] },
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(OccurrenceARendreEcran);
    modifications = [];
    fixture.componentInstance.modifiee.subscribe((message) => modifications.push(message));
    fixture.componentRef.setInput('occurrence', 'o1');
    fixture.componentRef.setInput('integree', integree);
    fixture.detectChanges();
  }

  async function ouvrirAvec(vue: OccurrenceARendre, integree = false): Promise<void> {
    creer(integree);
    expect(racine().textContent).toContain('Chargement de l’occurrence');
    http.expectOne(URL).flush(vue);
    await stabiliser();
  }

  /** Les champs liés par `ngModel` reçoivent leur valeur de façon asynchrone : on attend avant et après la saisie. */
  async function choisir(selecteur: string, valeur: string): Promise<void> {
    await fixture.whenStable();
    const champ = racine().querySelector<HTMLSelectElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  async function saisir(selecteur: string, valeur: string): Promise<void> {
    await fixture.whenStable();
    const champ = racine().querySelector<HTMLInputElement | HTMLTextAreaElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  function bouton(texte: string): HTMLButtonElement {
    return Array.from(racine().querySelectorAll<HTMLButtonElement>('button')).find((b) => b.textContent?.trim() === texte)!;
  }

  function soumettre(): void {
    racine().querySelector<HTMLFormElement>('form[aria-label]')!.dispatchEvent(new Event('submit'));
  }

  afterEach(() => http.verify());

  it('seul : titre de page, retour à l’agenda, ce qui était prévu, écarts, et la confirmation ouverte', async () => {
    await ouvrirAvec(occurrence());

    expect(racine().querySelector('h1')!.textContent).toContain('Service rendu');
    expect(racine().querySelector('a.retour')!.getAttribute('href')).toBe('/agenda');
    expect(racine().querySelector('.prevu')!.textContent).toContain('Boucher, Sophie');
    expect(racine().querySelector('.prevu')!.textContent).toContain('inf.tremblay');
    expect(racine().textContent).toContain('Non confirmé');
    expect(racine().querySelector('#titre-saisie')!.textContent).toContain('Confirmer le service');
  });

  it('en panneau : ni titre de page ni retour; sans intervenant ni usager ni écart, le dit', async () => {
    await ouvrirAvec(occurrence({ intervenants: [], usager: null, ecarts: [] }), true);
    expect(racine().querySelector('h1')).toBeNull();
    expect(racine().querySelector('a.retour')).toBeNull();
    expect(racine().querySelector('.prevu')!.textContent).toContain('Sans usager');
    expect(racine().querySelector('.liste .vide')).not.toBeNull();
  });

  it('confirme un service réalisé : période, durée, lieu, tâches; annonce et signale la modification', async () => {
    await ouvrirAvec(occurrence(), true);
    await choisir('#saisie-statut', 'r');
    expect(racine().querySelector('#saisie-motif')).toBeNull();
    await saisir('#saisie-duree', '50');
    const taches = racine().querySelectorAll<HTMLInputElement>('fieldset input[type="checkbox"]');
    taches[0].click();
    taches[1].click();
    taches[1].click();
    fixture.detectChanges();
    soumettre();

    const requete = http.expectOne(URL);
    expect(requete.request.method).toBe('POST');
    expect(requete.request.body).toEqual(jasmine.objectContaining({
      mode: 'PAR_L_INTERVENANT', statut: 'r', debut: '2027-03-02T09:00', fin: '2027-03-02T10:00', dureeMinutes: 50,
      lieu: 'Domicile', taches: ['t1'], motif: null,
    }));
    requete.flush(occurrence({ serviceRendu: rendu(), ecarts: [] }));
    await stabiliser();
    expect(racine().querySelector('p[role="status"]')!.textContent).toContain('Service confirmé.');
    expect(modifications).toEqual(['Service confirmé.']);
    expect(racine().querySelector('#titre-saisie')).toBeNull();
    expect(racine().querySelector('.version')!.textContent).toContain('Bain');
  });

  it('US-623 : le mode de réalisation se choisit, part avec le constat et se relit à la version', async () => {
    await ouvrirAvec(occurrence(), true);
    await choisir('#saisie-statut', 'r');
    const liste = racine().querySelector<HTMLSelectElement>('#saisie-mode-de-realisation')!;
    expect(racine().querySelector('label[for="saisie-mode-de-realisation"]')!.textContent).toContain('Mode de réalisation');
    expect(liste.getAttribute('aria-describedby')).toBe('aide-mode-de-realisation');
    expect(racine().querySelector('#aide-mode-de-realisation')!.textContent).toContain('I-CLSC');
    expect(Array.from(liste.options).map((option) => option.textContent!.trim()))
      .toEqual(['Non précisé', 'En présence, au domicile de l’usager', 'En visioconférence']);
    await choisir('#saisie-mode-de-realisation', 'md2');
    const recapitulatif = (o: OccurrenceARendre): string =>
      (fixture.componentInstance as unknown as { recapitulatif(o: OccurrenceARendre): string }).recapitulatif(o);
    expect(recapitulatif(occurrence())).toContain('Mode de réalisation : En visioconférence');
    expect(recapitulatif(occurrence({ choix: { ...occurrence().choix, modesDeRealisation: undefined } })))
      .toContain('Mode de réalisation : Non précisé');
    soumettre();

    const requete = http.expectOne(URL);
    expect(requete.request.body).toEqual(jasmine.objectContaining({ statut: 'r', modeDeRealisation: 'md2' }));
    requete.flush(occurrence({ serviceRendu: rendu({ versions: [
      version({ modeDeRealisation: { id: 'md2', libelle: 'En visioconférence' } }),
      version({ numero: 2, situation: 'EN_ATTENTE', modeDeRealisation: null })] }), ecarts: [] }));
    await stabiliser();
    const versions = racine().querySelectorAll('.version');
    expect(versions[0].textContent).toContain('Mode de réalisation : En visioconférence');
    expect(versions[1].textContent).toContain('Mode de réalisation : Non précisé');
  });

  it('US-623 : un service non réalisé ne propose ni n’envoie de mode; un serveur antérieur n’en offre aucun', async () => {
    const { modesDeRealisation: _sansModes, ...choixSansModes } = occurrence().choix;
    await ouvrirAvec(occurrence({ choix: choixSansModes }), true);
    await choisir('#saisie-statut', 'r');
    expect(Array.from(racine().querySelector<HTMLSelectElement>('#saisie-mode-de-realisation')!.options)
      .map((option) => option.value)).toEqual(['']);
    await choisir('#saisie-statut', 'n');
    expect(racine().querySelector('#saisie-mode-de-realisation')).toBeNull();
  });

  it('un service non réalisé exige son motif, puis sa précision; la saisie administrative, sa provenance', async () => {
    await ouvrirAvec(occurrence());
    await choisir('#saisie-mecanisme', 'SAISIE_ADMINISTRATIVE');
    expect(racine().querySelector('#saisie-provenance')).not.toBeNull();
    await saisir('#saisie-provenance', 'Feuille de route');
    await choisir('#saisie-statut', 'n');
    expect(racine().querySelector('label[for="saisie-motif"]')!.textContent).toContain('Motif (exigé)');
    expect(racine().querySelector('#saisie-debut')).toBeNull();
    await choisir('#saisie-motif', 'm1');
    await saisir('#saisie-precision', 'Hospitalisé');
    soumettre();

    const requete = http.expectOne(URL);
    expect(requete.request.body).toEqual(jasmine.objectContaining({
      mode: 'SAISIE_ADMINISTRATIVE', provenance: 'Feuille de route', statut: 'n', debut: null, motif: 'm1', precision: 'Hospitalisé',
    }));
    requete.flush({ detail: 'Le motif est exigé.' }, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(racine().querySelector('form [role="alert"]')!.textContent).toContain('Le motif est exigé.');
    expect(modifications).toEqual([]);
  });

  it('un statut sans nature laisse le motif facultatif', async () => {
    await ouvrirAvec(occurrence());
    await choisir('#saisie-statut', 'a');
    expect(racine().querySelector('#saisie-motif')).toBeNull();
    await choisir('#saisie-statut', 'n');
    await choisir('#saisie-motif', 'm2');
    expect(racine().querySelector('#saisie-precision')).toBeNull();
  });

  it('un mécanisme à preuve demande la preuve avant tout appel, avec le récapitulatif de la saisie', async () => {
    await ouvrirAvec(occurrence());
    await choisir('#saisie-statut', 'r');
    await choisir('#saisie-mecanisme', 'SIGNATURE_DE_L_USAGER');
    expect(racine().querySelector('ts-saisie-de-la-preuve')).not.toBeNull();
    soumettre();
    fixture.detectChanges();
    http.expectNone(URL);
    expect(racine().querySelector('form [role="alert"]')!.textContent!.trim()).not.toBe('');

    await choisir('#saisie-statut', 'n');
    await choisir('#saisie-motif', 'm1');
    await saisir('#saisie-precision', 'Absent');
    const recapitulatif = (fixture.componentInstance as unknown as { recapitulatif(o: OccurrenceARendre): string })
      .recapitulatif(occurrence());
    expect(recapitulatif).toContain('Usager absent — Absent');
    expect(recapitulatif).toContain('Non réalisé');
  });

  describe('signature de l’usager sur place (critère 7.6, ADR-0209)', () => {
    const SESSION: SessionSurPlace = { enveloppe: 'env-1', adresse: 'https://signer.vinasign.essai/integre/j',
      origine: 'https://signer.vinasign.essai', expireLe: '2027-03-02T10:20:00Z' };

    async function preparer(): Promise<void> {
      await ouvrirAvec(occurrence({ signatureSurPlace: { fournisseur: 'vinasign', origine: SESSION.origine } }));
      await choisir('#saisie-statut', 'r');
      await choisir('#saisie-mecanisme', 'SIGNATURE_DE_L_USAGER');
      await saisir('#preuve-signataire', 'Louise Tremblay');
      racine().querySelector<HTMLInputElement>('input[value="SUR_PLACE"]')!.click();
      fixture.detectChanges();
      await fixture.whenStable();
      fixture.detectChanges();
    }

    function fenetre(): FenetreSurPlaceDoublure | undefined {
      return fixture.debugElement.query(By.directive(FenetreSurPlaceDoublure))?.componentInstance;
    }

    async function ouvrirLaSession(): Promise<void> {
      soumettre();
      const ouverture = http.expectOne(`${URL}/signature-sur-place`);
      expect(ouverture.request.method).toBe('POST');
      expect(ouverture.request.body.preuve.signature).toEqual(
        { signataire: 'Louise Tremblay', qualite: 'USAGER', trace: null, enveloppe: null });
      ouverture.flush(SESSION);
      await stabiliser();
    }

    it('ouvre la session, puis confirme en nommant l’enveloppe que la personne a signée', async () => {
      await preparer();
      await ouvrirLaSession();
      expect(fenetre()!.session()).toEqual(SESSION);
      expect(fenetre()!.signataire()).toBe('Louise Tremblay');

      fenetre()!.signee.emit('env-1');
      const confirmation = http.expectOne(URL);
      expect(confirmation.request.body.preuve.signature.enveloppe).toBe('env-1');
      confirmation.flush(occurrence({ serviceRendu: rendu(), ecarts: [] }));
      await stabiliser();
      await stabiliser();
      expect(fenetre()).toBeUndefined();
      expect(modifications).toEqual(['Service confirmé.']);
    });

    it('fenêtre refermée sans signature : l’enveloppe est annulée, rien n’est confirmé, même si l’annulation échoue',
      async () => {
        await preparer();
        await ouvrirLaSession();
        fenetre()!.abandonnee.emit('env-1');
        const annulation = http.expectOne(`${URL}/signature-sur-place/env-1/annulation`);
        expect(annulation.request.body.preuve.signature.signataire).toBe('Louise Tremblay');
        annulation.flush({}, { status: 503, statusText: 'Indisponible' });
        await stabiliser();
        expect(fenetre()).toBeUndefined();
        expect(racine().textContent).toContain('Signature sur place abandonnée : rien n’est confirmé.');
        expect(modifications).toEqual([]);
      });

    it('la session refusée par le serveur se dit sous le formulaire, sans fenêtre', async () => {
      await preparer();
      soumettre();
      http.expectOne(`${URL}/signature-sur-place`).flush({ detail: 'Signature sur place non offerte.' },
        { status: 422, statusText: 'Refus' });
      await stabiliser();
      expect(fenetre()).toBeUndefined();
      expect(racine().querySelector('form [role="alert"]')!.textContent).toContain('Signature sur place non offerte.');
    });
  });

  it('les heures d’un appel relié sont reprises dans la saisie, et annoncées', async () => {
    await ouvrirAvec(occurrence());
    const appels = fixture.debugElement.query(By.directive(AppelsDoublure)).componentInstance as AppelsDoublure;
    appels.heures.emit({ debut: '2027-03-02T09:10:00', fin: '2027-03-02T09:55:00', minutes: 45 });
    await choisir('#saisie-statut', 'r');
    await stabiliser();
    expect(racine().querySelector('p[role="status"]')!.textContent).toContain('09:10');
    expect(racine().querySelector<HTMLInputElement>('#saisie-duree')!.value).toBe('45');
  });

  it('versions : situation, mécanisme, motif, correction, décision; la correction en attente se tranche', async () => {
    await ouvrirAvec(occurrence({
      serviceRendu: rendu({
        correctionEnAttente: 3,
        versions: [
          version({ situation: 'REMPLACEE', taches: [], decision: null }),
          version({ numero: 2, situation: 'REFUSEE', debut: null, motif: { id: 'm1', libelle: 'Usager absent' }, precision: 'Hospitalisé',
            motifDeCorrection: 'Erreur', provenance: 'Appel', mecanisme: 'SAISIE_ADMINISTRATIVE',
            decision: { approuvee: false, par: 'pil.roy', le: '2027-03-03T08:00:00', motif: 'Pas de preuve' } }),
          version({ numero: 3, situation: 'EN_ATTENTE', motif: { id: 'm2', libelle: 'Météo' },
            decision: null }),
          version({ numero: 4, situation: 'EN_VIGUEUR', decision: { approuvee: true, par: 'pil.roy', le: '2027-03-03T08:00:00', motif: null } }),
        ],
      }),
    }));
    const versions = racine().querySelectorAll('.version');
    expect(versions[0].textContent).toContain('Remplacée par une correction approuvée');
    expect(versions[1].textContent).toContain('Refusée par pil.roy — Pas de preuve');
    expect(versions[1].textContent).toContain('Usager absent — Hospitalisé');
    expect(versions[1].textContent).toContain('Saisie administrative a posteriori');
    expect(versions[3].textContent).toContain('Approuvée par pil.roy');
    expect(racine().textContent).toContain('La version 3 attend son approbation');
    expect(bouton('Proposer une correction')).toBeUndefined();

    await saisir('#motif-decision', 'Justifié');
    bouton('Refuser la correction').click();
    const refus = http.expectOne(urlApi('/api/services-rendus/sr1/corrections/3/decision'));
    expect(refus.request.body).toEqual({ approuver: false, motif: 'Justifié' });
    refus.flush({ detail: 'Déjà tranchée.' }, { status: 409, statusText: 'Conflit' });
    await stabiliser();
    expect(racine().querySelector('[role="alert"]')!.textContent).toContain('Déjà tranchée.');

    racine().querySelector<HTMLFormElement>('.version form')!.dispatchEvent(new Event('submit'));
    http.expectOne(urlApi('/api/services-rendus/sr1/corrections/3/decision')).flush(occurrence({ serviceRendu: rendu() }));
    await stabiliser();
    expect(modifications).toEqual(['Correction approuvée.']);
  });

  it('propose une correction : le formulaire s’ouvre, se ferme, puis soumet son motif', async () => {
    await ouvrirAvec(occurrence({ serviceRendu: rendu(), mecanismes: ['SIGNATURE_DE_L_USAGER', 'SAISIE_ADMINISTRATIVE'] }));
    expect(racine().querySelector('#titre-saisie')).toBeNull();
    const proposer = bouton('Proposer une correction');
    proposer.click();
    fixture.detectChanges();
    expect(proposer.getAttribute('aria-expanded')).toBe('true');
    await fixture.whenStable();
    fixture.detectChanges();
    expect(racine().querySelector<HTMLSelectElement>('#saisie-mecanisme')!.value).toBe('SAISIE_ADMINISTRATIVE');
    bouton('Fermer').click();
    fixture.detectChanges();
    expect(racine().querySelector('#titre-saisie')).toBeNull();

    proposer.click();
    fixture.detectChanges();
    await saisir('#saisie-provenance', 'Appel');
    await choisir('#saisie-statut', 'r');
    await saisir('#saisie-motif-correction', 'Durée mal saisie');
    soumettre();
    const requete = http.expectOne(urlApi('/api/services-rendus/sr1/corrections'));
    expect(requete.request.body).toEqual(jasmine.objectContaining({ motif: 'Durée mal saisie' }));
    requete.flush(occurrence({ serviceRendu: rendu({ correctionEnAttente: 2 }) }));
    await stabiliser();
    expect(modifications).toEqual(['Correction soumise : elle attend son approbation.']);
  });

  it('occurrence annulée, puis aucun mécanisme offert : le dit sans formulaire', async () => {
    await ouvrirAvec(occurrence({ annulee: true }));
    expect(racine().textContent).toContain('Occurrence annulée à la planification');
    expect(racine().querySelector('#titre-saisie')).toBeNull();
    TestBed.resetTestingModule();

    await ouvrirAvec(occurrence({ mecanismes: [], peutProposer: false }));
    expect(racine().textContent).toContain('Aucun mécanisme de confirmation ne vous est offert');
  });

  it('une occurrence introuvable le dit, sans formulaire; les gestes sans occurrence lue ne font rien', async () => {
    creer();
    http.expectOne(URL).flush({}, { status: 404, statusText: 'Introuvable' });
    await stabiliser();
    expect(racine().querySelector('.vide[role="alert"]')!.textContent).toContain('introuvable');

    const ecran = fixture.componentInstance as unknown as {
      ouvrir(g: string): void; enregistrer(g: string): Promise<void>; decider(v: Version, a: boolean): Promise<void>;
    };
    ecran.ouvrir('confirmer');
    await ecran.enregistrer('confirmer');
    await ecran.decider(version(), true);
    http.expectNone(() => true);
  });
});
