import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { LibellesDeLInterface } from '../../noyau/libelles';
import { CompteDuPortailDeLUsager } from './compte-du-portail';
import {
  CompteDuPortail,
  InvitationAuPortail,
  InvitationRemise,
  ServicePortailDeLUsager,
} from './service-portail-de-l-usager';

function compte(valeurs: Partial<CompteDuPortail> = {}): CompteDuPortail {
  return { identifiant: 'u7kq-3mpx-9w', actif: true, secondFacteurConfigure: true, questionsDefinies: true,
    suspension: null, ...valeurs };
}

function invitation(valeurs: Partial<InvitationAuPortail> = {}): InvitationAuPortail {
  return {
    identifiant: 'i-u', nature: 'USAGER', etat: 'CONSOMMEE', emiseA: '2026-12-12T15:00:00Z',
    echeance: '2026-12-15T15:00:00Z', emisePar: 'inf.roy', revoqueeA: null, nomDuProche: null, ...valeurs,
  };
}

const REMISE: InvitationRemise = { invitation: invitation({ etat: 'ACTIVE' }), codeDeRemise: 'K7MQ3PXW',
  lienDActivation: '/activation#jeton=abc', remise: { lien: 'EN_PERSONNE', code: 'EN_PERSONNE' } };

/** US-645 (ADR-0244) : état du compte, suspension, réémission, second facteur réinitialisé après vérification. */
describe('Compte du portail de l’usager', () => {
  let service: jasmine.SpyObj<ServicePortailDeLUsager>;
  let fixture: ComponentFixture<CompteDuPortailDeLUsager>;
  let reemises: InvitationRemise[];
  let annonces: string[];
  let modifications: number;

  beforeEach(() => {
    service = jasmine.createSpyObj<ServicePortailDeLUsager>('ServicePortailDeLUsager',
      ['reemettre', 'questions', 'reinitialiserLeSecondFacteur']);
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(),
        { provide: ServicePortailDeLUsager, useValue: service }],
    });
  });

  async function monter(ouvert: CompteDuPortail | null, derniere: InvitationAuPortail | null = null): Promise<void> {
    fixture = TestBed.createComponent(CompteDuPortailDeLUsager);
    fixture.componentRef.setInput('usager', 'u-1');
    fixture.componentRef.setInput('compte', ouvert);
    fixture.componentRef.setInput('invitation', derniere);
    reemises = [];
    annonces = [];
    modifications = 0;
    fixture.componentInstance.reemise.subscribe((remise) => reemises.push(remise));
    fixture.componentInstance.annonce.subscribe((annonce) => annonces.push(annonce));
    fixture.componentInstance.modifie.subscribe(() => modifications++);
    await stable();
  }

  async function stable(): Promise<void> {
    fixture.detectChanges();
    await fixture.whenStable();
    await new Promise((fin) => setTimeout(fin, 0));
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const texte = (): string => racine().textContent ?? '';

  function bouton(libelle: string): HTMLButtonElement | undefined {
    return [...racine().querySelectorAll('button')].find((un) => un.textContent?.trim() === libelle);
  }

  async function cliquer(libelle: string): Promise<void> {
    const trouve = bouton(libelle);
    expect(trouve).withContext(libelle).toBeDefined();
    trouve!.click();
    await stable();
  }

  async function choisirLesQuestions(): Promise<void> {
    const radio = racine().querySelector<HTMLInputElement>('input[value="QUESTIONS_VERIFIEES"]')!;
    radio.checked = true;
    radio.dispatchEvent(new Event('change'));
    await stable();
  }

  async function soumettre(): Promise<void> {
    racine().querySelector('form')!.dispatchEvent(new Event('submit'));
    await stable();
  }

  function saisir(selecteur: string, valeur: string): void {
    const champ = racine().querySelector<HTMLInputElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  it('sans compte ni invitation : le dit, et n’offre aucun geste', async () => {
    await monter(null);
    expect(texte()).toContain("Aucun compte n'est ouvert pour l'usager.");
    expect(racine().querySelectorAll('button').length).toBe(0);
  });

  it('sans compte, une invitation active ou échue se réémet; une révoquée non', async () => {
    await monter(null, invitation({ etat: 'ECHUE' }));
    expect(bouton("Réémettre l'invitation")).toBeDefined();
    fixture.componentRef.setInput('invitation', invitation({ etat: 'ACTIVE' }));
    await stable();
    expect(bouton("Réémettre l'invitation")).toBeDefined();
    fixture.componentRef.setInput('invitation', invitation({ etat: 'REVOQUEE' }));
    await stable();
    expect(bouton("Réémettre l'invitation")).toBeUndefined();
  });

  it('un compte actif : identifiant, état, second facteur, et les deux gestes', async () => {
    await monter(compte());
    expect(texte()).toContain('u7kq-3mpx-9w');
    expect(texte()).toContain('Actif');
    expect(texte()).toContain('Configuré');
    expect(bouton("Réémettre l'invitation")).toBeDefined();
    expect(bouton('Réinitialiser le second facteur')).toBeDefined();
  });

  it('sans second facteur : la réinitialisation n’est pas offerte', async () => {
    await monter(compte({ secondFacteurConfigure: false }));
    expect(texte()).toContain('Non configuré');
    expect(bouton('Réinitialiser le second facteur')).toBeUndefined();
  });

  it('un compte inactif sans suspension n’offre aucun geste', async () => {
    await monter(compte({ actif: false }));
    expect(texte()).toContain('Inactif');
    expect(racine().querySelectorAll('button').length).toBe(0);
  });

  for (const [motif, attendu, aide] of [
    ['FIN_DU_SUIVI', 'fin du suivi', 'clôture du dernier épisode'],
    ['DECES', 'décès signalé', 'invitations révoquées'],
    ['FUSION_DE_DOSSIERS', 'fusion de dossiers', 'dossier conservé'],
    ['INAPTITUDE', 'inaptitude consignée', 'son représentant agit'],
  ] as const) {
    it(`suspendu (${motif}) : la suspension est dite, avec son motif, et aucun geste n’est offert`, async () => {
      await monter(compte({ actif: false, suspension: { motif, depuis: '2026-12-01T15:00:00Z' } }));
      expect(texte()).toContain('Suspendu');
      expect(texte()).toContain(attendu);
      expect(texte()).toContain(aide);
      expect(racine().querySelectorAll('button').length).toBe(0);
    });
  }

  it('réémet par la remise choisie et remonte l’invitation au portail', async () => {
    service.reemettre.and.resolveTo(REMISE);
    await monter(compte());
    await cliquer("Réémettre l'invitation");
    expect(texte()).toContain("L'invitation précédente cesse aussitôt de fonctionner.");
    await soumettre();
    expect(service.reemettre).toHaveBeenCalledOnceWith('u-1',
      { canalDuLien: 'EN_PERSONNE', canalDuCode: 'EN_PERSONNE', langue: 'fr-CA' });
    expect(reemises).toEqual([REMISE]);
    expect(racine().querySelector('form')).toBeNull();
  });

  it('en anglais, la remise proposée part en anglais', async () => {
    spyOn(TestBed.inject(LibellesDeLInterface), 'langueServie').and.returnValue('en');
    service.reemettre.and.resolveTo(REMISE);
    await monter(compte());
    await cliquer("Réémettre l'invitation");
    await soumettre();
    expect(service.reemettre.calls.mostRecent().args[1].langue).toBe('en-CA');
  });

  it('une réémission refusée laisse le formulaire ouvert, sans rien remonter', async () => {
    service.reemettre.and.rejectWith(new Error('422'));
    await monter(compte());
    await cliquer("Réémettre l'invitation");
    await soumettre();
    expect(reemises).toEqual([]);
    expect(racine().querySelector('form')).not.toBeNull();
  });

  it('annuler ferme le formulaire et rend le focus au geste', async () => {
    await monter(compte());
    await cliquer("Réémettre l'invitation");
    await cliquer('Annuler');
    expect(racine().querySelector('form')).toBeNull();
    await cliquer('Réinitialiser le second facteur');
    await cliquer('Annuler');
    expect(racine().querySelector('form')).toBeNull();
    expect(document.activeElement?.id).toBe('compte-reinitialiser');
  });

  it('en personne : exige l’attestation de la pièce, puis réinitialise et l’annonce', async () => {
    service.reinitialiserLeSecondFacteur.and.resolveTo();
    await monter(compte());
    await cliquer('Réinitialiser le second facteur');
    await soumettre();
    expect(texte()).toContain("Attestez la vérification de la pièce d'identité.");
    expect(racine().querySelector('form')!.getAttribute('aria-describedby')).toContain('erreur-reinitialiser');
    expect(service.reinitialiserLeSecondFacteur).not.toHaveBeenCalled();

    const piece = racine().querySelector<HTMLInputElement>('input[name="pieceVerifiee"]')!;
    piece.checked = true;
    piece.dispatchEvent(new Event('change'));
    await stable();
    await soumettre();
    expect(service.reinitialiserLeSecondFacteur).toHaveBeenCalledOnceWith('u-1',
      { verification: 'EN_PERSONNE', pieceVerifiee: true, reponses: null });
    expect(annonces).toEqual(["Second facteur réinitialisé. L'usager en inscrira un nouveau à sa prochaine connexion."]);
    expect(modifications).toBe(1);
    expect(racine().querySelector('form')).toBeNull();
  });

  it('par les questions : lit les énoncés une fois, exige chaque réponse, puis les envoie nettoyées', async () => {
    service.questions.and.resolveTo(['Ville natale ?', 'Premier animal ?']);
    service.reinitialiserLeSecondFacteur.and.resolveTo();
    await monter(compte());
    await cliquer('Réinitialiser le second facteur');
    await choisirLesQuestions();
    expect(texte()).toContain('Ville natale ?');
    expect(texte()).toContain('Premier animal ?');

    saisir('#reponse-0', ' Québec ');
    await soumettre();
    expect(texte()).toContain('Inscrivez chacune des réponses données par l’usager.');

    const enPersonne = racine().querySelector<HTMLInputElement>('input[value="EN_PERSONNE"]')!;
    enPersonne.checked = true;
    enPersonne.dispatchEvent(new Event('change'));
    await stable();
    await choisirLesQuestions();
    expect(service.questions).toHaveBeenCalledTimes(1);

    saisir('#reponse-0', ' Québec ');
    saisir('#reponse-1', 'Pompon');
    await soumettre();
    expect(service.reinitialiserLeSecondFacteur).toHaveBeenCalledOnceWith('u-1',
      { verification: 'QUESTIONS_VERIFIEES', pieceVerifiee: false, reponses: ['Québec', 'Pompon'] });
  });

  it('des questions illisibles ramènent à la vérification en personne', async () => {
    service.questions.and.rejectWith(new Error('422'));
    await monter(compte());
    await cliquer('Réinitialiser le second facteur');
    await choisirLesQuestions();
    expect(racine().querySelector<HTMLInputElement>('input[value="EN_PERSONNE"]')!.checked).toBeTrue();
    expect(racine().querySelector('input[name="pieceVerifiee"]')).not.toBeNull();
  });

  it('sans questions rédigées, le choix des questions est désactivé et dit pourquoi', async () => {
    await monter(compte({ questionsDefinies: false }));
    await cliquer('Réinitialiser le second facteur');
    const radio = racine().querySelector<HTMLInputElement>('input[value="QUESTIONS_VERIFIEES"]')!;
    expect(radio.disabled).toBeTrue();
    expect(radio.getAttribute('aria-describedby')).toBe('aide-questions-absentes');
    expect(texte()).toContain("L'usager n'a rédigé aucune question de récupération.");
  });

  it('une réinitialisation refusée (identité non vérifiée) laisse le formulaire ouvert', async () => {
    service.reinitialiserLeSecondFacteur.and.rejectWith(new Error('422'));
    await monter(compte());
    await cliquer('Réinitialiser le second facteur');
    const piece = racine().querySelector<HTMLInputElement>('input[name="pieceVerifiee"]')!;
    piece.checked = true;
    piece.dispatchEvent(new Event('change'));
    await stable();
    await soumettre();
    expect(annonces).toEqual([]);
    expect(racine().querySelector('form')).not.toBeNull();
  });
});
