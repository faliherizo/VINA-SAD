import { NgTemplateOutlet } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, input } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FormsModule } from '@angular/forms';

import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';
import { Notifications } from '../../noyau/notifications';
import { MandatsDesPartenaires } from './mandats-des-partenaires';
import { Mandat, ServicePartenaires } from './service-partenaires';

/** Doublures des volets du mandat : chacun a ses propres essais; ici, seul compte ce qu'on leur passe. */
@Component({ selector: 'ts-pieces-partagees', template: '<p class="volet">partagees {{ mandat() }} {{ enCours() }}</p>' })
class PiecesPartageesDouble {
  readonly mandat = input<string>();
  readonly enCours = input<boolean>();
}
@Component({ selector: 'ts-services-declares', template: '<p class="volet">services {{ mandat() }}</p>' })
class ServicesDeclaresDouble {
  readonly mandat = input<string>();
  readonly enCours = input<boolean>();
}
@Component({ selector: 'ts-pieces-deposees', template: '<p class="volet">deposees {{ mandat() }}</p>' })
class PiecesDeposeesDouble {
  readonly mandat = input<string>();
  readonly enCours = input<boolean>();
}

function mandat(identifiant: string, changements: Partial<Mandat> = {}): Mandat {
  return {
    identifiant,
    partenaire: { identifiant: 'p1', libelle: 'Aide à domicile Nord' },
    nomUsager: 'Usager Fictif',
    demande: 'd1',
    objet: 'Entretien hebdomadaire',
    service: { identifiant: 'svc-1', libelle: 'Entretien ménager' },
    equipe: { identifiant: 'eq-1', libelle: 'Équipe SAD Nord' },
    acceptePar: 'partenaire.un',
    confieLe: '2026-01-05T14:00:00Z',
    echeance: '2026-06-30T00:00:00Z',
    enCours: true,
    terminePar: null,
    termineLe: null,
    motifDeFin: null,
    partageAdmis: true,
    messages: [
      { auteur: 'intervenante', cote: 'ETABLISSEMENT', ecritLe: '2026-01-06T09:00:00Z', texte: 'Bienvenue.' },
      { auteur: 'partenaire.un', cote: 'PARTENAIRE', ecritLe: '2026-01-06T10:00:00Z', texte: 'Merci.' },
    ],
    signalements: [
      {
        identifiant: 's1', nature: { identifiant: 'n1', libelle: 'Chute' }, description: 'Chute sans blessure',
        signalePar: 'partenaire.un', signaleLe: '2026-01-07T11:00:00Z', prisEnChargePar: null, prisEnChargeLe: null, suite: null,
      },
      {
        identifiant: 's2', nature: { identifiant: 'n2', libelle: 'Absence' }, description: 'Porte close',
        signalePar: 'partenaire.un', signaleLe: '2026-01-08T11:00:00Z', prisEnChargePar: 'intervenante',
        prisEnChargeLe: '2026-01-08T12:00:00Z', suite: 'Appel à la famille',
      },
    ],
    ...changements,
  };
}

/** Critères 8.4 et 8.5 (ADR-0047) : les mandats confiés aux partenaires, vus de l'établissement. */
describe('Mandats des partenaires', () => {
  let service: jasmine.SpyObj<ServicePartenaires>;
  let notifications: jasmine.SpyObj<Notifications>;

  beforeEach(() => {
    service = jasmine.createSpyObj<ServicePartenaires>('ServicePartenaires', [
      'mandats', 'ecrireAuPartenaire', 'terminer', 'prendreEnCharge',
    ]);
    service.mandats.and.resolveTo([
      mandat('m1'),
      mandat('m2', {
        partenaire: { identifiant: 'p2', libelle: 'Transport Sud' }, objet: null, echeance: null, enCours: false,
        termineLe: '2026-02-01T08:00:00Z', motifDeFin: 'Service rendu', partageAdmis: false, messages: [], signalements: [],
      }),
    ]);
    notifications = jasmine.createSpyObj<Notifications>('Notifications', ['succes']);
    TestBed.configureTestingModule({
      providers: [
        { provide: ServicePartenaires, useValue: service },
        { provide: Notifications, useValue: notifications },
      ],
    });
    TestBed.overrideComponent(MandatsDesPartenaires, {
      set: {
        imports: [AnnonceDuRefus, FormsModule, NgTemplateOutlet, PiecesDeposeesDouble, PiecesPartageesDouble, ServicesDeclaresDouble],
      },
    });
  });

  async function stabiliser(fixture: ComponentFixture<MandatsDesPartenaires>): Promise<void> {
    fixture.detectChanges();
    await fixture.whenStable();
    await new Promise((fin) => setTimeout(fin));
    fixture.detectChanges();
  }

  async function monter(): Promise<ComponentFixture<MandatsDesPartenaires>> {
    const fixture = TestBed.createComponent(MandatsDesPartenaires);
    await stabiliser(fixture);
    return fixture;
  }

  function page(fixture: ComponentFixture<MandatsDesPartenaires>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  /** Le formulaire ouvert, ngModel y écrit sa valeur de départ au tour suivant : on l'attend avant de saisir. */
  async function cliquer(fixture: ComponentFixture<MandatsDesPartenaires>, libelle: string): Promise<HTMLButtonElement> {
    const bouton = page(fixture).querySelector<HTMLButtonElement>(`button[aria-label="${libelle}"]`)!;
    bouton.click();
    await stabiliser(fixture);
    return bouton;
  }

  function saisir(fixture: ComponentFixture<MandatsDesPartenaires>, selecteur: string, valeur: string): void {
    const champ = page(fixture).querySelector<HTMLInputElement | HTMLTextAreaElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
  }

  async function soumettre(fixture: ComponentFixture<MandatsDesPartenaires>, libelle: string): Promise<void> {
    page(fixture).querySelector<HTMLFormElement>(`form[aria-label="${libelle}"]`)!.dispatchEvent(new Event('submit'));
    await stabiliser(fixture);
  }

  it('montre chaque mandat : usager, équipe, échéance, échanges, signalements et volets', async () => {
    const fixture = await monter();
    const [enCours, termine] = [...page(fixture).querySelectorAll('li.ligne')];
    expect(enCours.textContent).toContain('Usager Fictif — Entretien hebdomadaire');
    expect(enCours.textContent).toContain('Équipe : Équipe SAD Nord · confié le 2026-01-05 14:00 par partenaire.un');
    expect(enCours.textContent).toContain('· échéance de la demande : 2026-06-30 00:00');
    expect(enCours.querySelector('.statut')?.textContent?.trim()).toBe('En cours');
    const messages = [...enCours.querySelectorAll('ul[aria-label="Messages du mandat de Aide à domicile Nord"] li')];
    expect(messages[0].textContent).toContain('Établissement — intervenante');
    expect(messages[1].textContent).toContain('Partenaire — partenaire.un');
    expect(enCours.textContent).toContain('— pris en charge par intervenante : Appel à la famille');
    expect(enCours.querySelectorAll('button[aria-label^="Prendre en charge"]').length).toBe(1);
    expect([...enCours.querySelectorAll('.volet')].map((v) => v.textContent?.trim()))
      .toEqual(['partagees m1 true', 'services m1', 'deposees m1']);

    expect(termine.textContent).toContain('Usager Fictif');
    expect(termine.textContent).not.toContain('échéance');
    expect(termine.querySelector('.statut')?.textContent?.trim()).toBe('Terminé le 2026-02-01 08:00 : Service rendu');
    expect(termine.textContent).toContain('Échanges retenus : l’usager n’admet pas le partage.');
    expect(termine.textContent).toContain('Aucun signalement.');
    expect(termine.querySelector('.actions')).toBeNull();
  });

  it('un mandat en cours sans message le dit; aucun mandat, l’écran le dit; un refus de lecture s’affiche', async () => {
    service.mandats.and.resolveTo([mandat('m1', { messages: [] })]);
    let fixture = await monter();
    expect(page(fixture).textContent).toContain('Aucun message.');

    service.mandats.and.rejectWith(new HttpErrorResponse({ status: 403, error: { detail: 'Lecture refusée.' } }));
    fixture = await monter();
    expect(page(fixture).querySelector('[role="alert"]')?.textContent).toContain('Lecture refusée.');
    expect(page(fixture).querySelector('li.vide')?.textContent).toContain('Aucun mandat confié');
  });

  it('écrit au partenaire, puis relit les mandats', async () => {
    const fixture = await monter();
    const bouton = await cliquer(fixture, 'Écrire à Aide à domicile Nord');
    expect(bouton.getAttribute('aria-expanded')).toBe('true');
    saisir(fixture, '#message-m1', 'Visite décalée à jeudi.');
    service.ecrireAuPartenaire.and.resolveTo(mandat('m1'));
    await soumettre(fixture, 'Écrire au partenaire');
    expect(service.ecrireAuPartenaire).toHaveBeenCalledWith('m1', 'Visite décalée à jeudi.');
    expect(notifications.succes).toHaveBeenCalledWith('Message envoyé à Aide à domicile Nord.');
    expect(page(fixture).querySelector('[role="status"]')?.textContent).toBe('Message envoyé à Aide à domicile Nord.');
    expect(page(fixture).querySelector('form')).toBeNull();
    expect(service.mandats).toHaveBeenCalledTimes(2);
  });

  it('met fin au mandat; un refus reste affiché dans le formulaire, Annuler le referme', async () => {
    const fixture = await monter();
    await cliquer(fixture, 'Mettre fin au mandat de Aide à domicile Nord');
    saisir(fixture, '#fin-m1', 'Usager déménagé');
    service.terminer.and.rejectWith(new HttpErrorResponse({ status: 422, error: { detail: 'Le mandat est terminé.' } }));
    await soumettre(fixture, 'Mettre fin au mandat');
    expect(service.terminer).toHaveBeenCalledWith('m1', 'Usager déménagé');
    expect(page(fixture).querySelector('form [role="alert"]')?.textContent).toContain('Le mandat est terminé.');
    expect(notifications.succes).not.toHaveBeenCalled();

    service.terminer.and.resolveTo(mandat('m1'));
    await soumettre(fixture, 'Mettre fin au mandat');
    expect(notifications.succes).toHaveBeenCalledWith('Mandat terminé.');

    await cliquer(fixture, 'Mettre fin au mandat de Aide à domicile Nord');
    const annuler = [...page(fixture).querySelectorAll<HTMLButtonElement>('form button')].find((b) => b.textContent?.trim() === 'Annuler')!;
    annuler.click();
    fixture.detectChanges();
    expect(page(fixture).querySelector('form')).toBeNull();
  });

  it('prend un signalement en charge avec la suite donnée; ouvrir un geste vide la saisie précédente', async () => {
    const fixture = await monter();
    await cliquer(fixture, 'Écrire à Aide à domicile Nord');
    saisir(fixture, '#message-m1', 'brouillon');
    const prendre = await cliquer(fixture, 'Prendre en charge : Chute sans blessure');
    expect(prendre.getAttribute('aria-expanded')).toBe('true');
    expect(page(fixture).querySelector('#message-m1')).toBeNull();
    expect(page(fixture).querySelector<HTMLTextAreaElement>('#suite-s1')?.value).toBe('');
    saisir(fixture, '#suite-s1', 'Visite de l’infirmière demain.');
    service.prendreEnCharge.and.resolveTo(mandat('m1'));
    await soumettre(fixture, 'Prendre le signalement en charge');
    expect(service.prendreEnCharge).toHaveBeenCalledWith('s1', 'Visite de l’infirmière demain.');
    expect(notifications.succes).toHaveBeenCalledWith('Signalement pris en charge.');
  });
});
