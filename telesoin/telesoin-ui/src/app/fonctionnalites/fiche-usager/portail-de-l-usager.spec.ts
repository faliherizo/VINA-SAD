import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { CLASSE_D_IMPRESSION, PortailDeLUsager } from './portail-de-l-usager';
import { ServiceFicheUsager } from './service-fiche-usager';
import {
  InvitationAuPortail,
  InvitationRemise,
  ProcheLie,
  ServicePortailDeLUsager,
  VuePortail,
} from './service-portail-de-l-usager';

function invitation(valeurs: Partial<InvitationAuPortail>): InvitationAuPortail {
  return {
    identifiant: 'i-u', nature: 'USAGER', etat: 'ACTIVE', emiseA: '2026-12-12T15:00:00Z',
    echeance: '2026-12-15T15:00:00Z', emisePar: 'inf.roy', revoqueeA: null, nomDuProche: null, ...valeurs,
  };
}

function proche(rang: number, valeurs: Partial<ProcheLie> = {}): ProcheLie {
  return {
    consentement: `c-${rang}`, identifiant: `proche.${rang}`, nom: `Proche ${rang}`, consultation: true, saisie: false,
    notifications: true, accordeA: '2026-12-01T15:00:00Z', ...valeurs,
  };
}

const VIDE: VuePortail = { invitationDeLUsager: null, invitationsDeProches: [], prochesLies: [] };

function remise(valeurs: Partial<InvitationAuPortail> = {}): InvitationRemise {
  return { invitation: invitation(valeurs), codeDeRemise: 'K7MQ3PXW', lienDActivation: '/activation#jeton=abc' };
}

const attendre = (ms: number): Promise<void> => new Promise((fin) => setTimeout(fin, ms));

/** US-642 (ADR-0244) : inviter au portail, code remis une seule fois, proches liés, invités et déliés. */
describe('Accès au portail de l’usager', () => {
  let service: jasmine.SpyObj<ServicePortailDeLUsager>;
  let fiches: jasmine.SpyObj<ServiceFicheUsager>;
  let fixture: ComponentFixture<PortailDeLUsager>;

  beforeEach(() => {
    service = jasmine.createSpyObj<ServicePortailDeLUsager>('ServicePortailDeLUsager',
      ['lire', 'inviterLUsager', 'inviterUnProche', 'revoquer', 'lier', 'delier']);
    fiches = jasmine.createSpyObj<ServiceFicheUsager>('ServiceFicheUsager', ['chercherDesProches']);
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(),
        { provide: ServicePortailDeLUsager, useValue: service },
        { provide: ServiceFicheUsager, useValue: fiches }],
    });
  });

  async function monter(vue: VuePortail): Promise<void> {
    service.lire.and.resolveTo(vue);
    fixture = TestBed.createComponent(PortailDeLUsager);
    fixture.componentRef.setInput('usager', 'u-1');
    fixture.detectChanges();
    await stable();
  }

  async function stable(): Promise<void> {
    await fixture.whenStable();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const texte = (): string => racine().textContent ?? '';
  const annonce = (): string => racine().querySelector('[role="status"].annonce')?.textContent?.trim() ?? '';

  function bouton(libelle: string): HTMLButtonElement | undefined {
    return [...racine().querySelectorAll('button')].find((un) => un.textContent?.trim() === libelle);
  }

  async function cliquer(libelle: string): Promise<void> {
    const trouve = bouton(libelle);
    expect(trouve).withContext(libelle).toBeDefined();
    trouve!.click();
    await stable();
  }

  function saisir(selecteur: string, valeur: string): void {
    const champ = racine().querySelector<HTMLInputElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  function cocher(nom: string, coche: boolean): void {
    const caseACocher = racine().querySelector<HTMLInputElement>(`input[name="${nom}"]`)!;
    caseACocher.checked = coche;
    caseACocher.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  async function soumettre(): Promise<void> {
    racine().querySelector('form')!.dispatchEvent(new Event('submit'));
    await stable();
  }

  it('sans invitation : le dit, et propose d’inviter l’usager', async () => {
    await monter(VIDE);

    expect(texte()).toContain("Aucune invitation n'a été émise pour l'usager.");
    expect(texte()).toContain("Aucun proche aidant n'est lié au dossier.");
    expect(texte()).toContain("Aucune invitation de proche n'a été émise.");
    expect(bouton('Inviter au portail')).toBeDefined();
    expect(bouton("Révoquer l'invitation")).toBeUndefined();
  });

  it('une lecture refusée se dit, sans rien montrer d’autre', async () => {
    service.lire.and.rejectWith(new Error('403'));
    fixture = TestBed.createComponent(PortailDeLUsager);
    fixture.componentRef.setInput('usager', 'u-1');
    fixture.detectChanges();
    await stable();

    expect(texte()).toContain("L'accès au portail ne peut pas être lu pour le moment.");
    expect(bouton('Inviter au portail')).toBeUndefined();
  });

  it('invite l’usager : le code s’affiche une fois, groupé, copiable et imprimable, puis disparaît', async () => {
    await monter(VIDE);
    service.inviterLUsager.and.resolveTo(remise());
    service.lire.and.resolveTo({ ...VIDE, invitationDeLUsager: invitation({}) });

    await cliquer('Inviter au portail');

    expect(service.inviterLUsager).toHaveBeenCalledOnceWith('u-1');
    expect(racine().querySelector('[data-code]')?.textContent).toBe('K7MQ 3PXW');
    expect(texte()).toContain('/activation#jeton=abc');
    expect(texte()).toContain("Pour l'usager");
    expect(annonce()).toBe('Invitation émise. Remettez le code : il ne sera plus affiché.');
    expect(texte()).toContain('Active, en attente de l’activation');
    expect(bouton('Inviter au portail')).withContext('une seule invitation active').toBeUndefined();
    expect(JSON.stringify(localStorage) + JSON.stringify(sessionStorage)).not.toContain('K7MQ3PXW');

    const presse = spyOn(navigator.clipboard, 'writeText').and.resolveTo();
    await cliquer('Copier le code');
    expect(presse).toHaveBeenCalledOnceWith('K7MQ3PXW');
    expect(annonce()).toBe('Code copié.');

    let classeALImpression = false;
    spyOn(window, 'print').and.callFake(() => {
      classeALImpression = document.body.classList.contains(CLASSE_D_IMPRESSION);
    });
    await cliquer('Imprimer');
    expect(classeALImpression).toBeTrue();
    expect(document.body.classList).not.toContain(CLASSE_D_IMPRESSION);

    await cliquer("J'ai remis le code");
    expect(racine().querySelector('[data-code]')).toBeNull();
    expect(texte()).not.toContain('K7MQ');
    expect(annonce()).toBe("Code retiré de l'écran.");
  });

  it('une copie refusée par le navigateur dit de recopier le code', async () => {
    await monter(VIDE);
    service.inviterLUsager.and.resolveTo(remise());
    await cliquer('Inviter au portail');
    spyOn(navigator.clipboard, 'writeText').and.rejectWith(new Error('refus'));

    await cliquer('Copier le code');

    expect(annonce()).toBe("Le code n'a pas pu être copié : recopiez-le à la main.");
  });

  it('une invitation refusée par le serveur ne montre aucun code', async () => {
    await monter(VIDE);
    service.inviterLUsager.and.rejectWith(new Error('422'));

    await cliquer('Inviter au portail');

    expect(racine().querySelector('[data-code]')).toBeNull();
    expect(bouton('Inviter au portail')?.disabled).toBeFalse();
  });

  it('révoque l’invitation active après confirmation dans le flux; annuler ne fait rien', async () => {
    await monter({ ...VIDE, invitationDeLUsager: invitation({}) });

    await cliquer("Révoquer l'invitation");
    expect(texte()).toContain("Révoquer l'invitation de l'usager ?");
    await cliquer('Annuler');
    expect(service.revoquer).not.toHaveBeenCalled();
    expect(texte()).not.toContain("Révoquer l'invitation de l'usager ?");

    service.revoquer.and.resolveTo();
    service.lire.and.resolveTo({ ...VIDE, invitationDeLUsager: invitation({ etat: 'REVOQUEE',
      revoqueeA: '2026-12-13T15:00:00Z' }) });
    await cliquer("Révoquer l'invitation");
    await cliquer('Oui, révoquer');

    expect(service.revoquer).toHaveBeenCalledOnceWith('u-1', 'i-u');
    expect(annonce()).toBe('Invitation révoquée.');
    expect(texte()).toContain('Révoquée le');
    expect(bouton('Inviter au portail')).withContext('une révoquée se remplace').toBeDefined();
  });

  it('dit en toutes lettres une invitation échue ou activée', async () => {
    await monter({ ...VIDE, invitationDeLUsager: invitation({ etat: 'ECHUE' }) });
    expect(texte()).toContain('Échue sans avoir été activée');

    await monter({ ...VIDE, invitationDeLUsager: invitation({ etat: 'CONSOMMEE' }) });
    expect(texte()).toContain('Activée : le compte est ouvert');
    expect(racine().querySelector('.ts-badge--succes')).not.toBeNull();
  });

  it('liste les proches liés, page par page, avec leur portée en mots, et en délie un', async () => {
    const proches = Array.from({ length: 12 }, (_, rang) => proche(rang + 1));
    proches[0] = proche(1, { saisie: true, notifications: false });
    await monter({ ...VIDE, prochesLies: proches });

    expect(texte()).toContain('Proche 1');
    expect(texte()).toContain('Peut : consulter le dossier, saisir des mesures');
    expect(texte()).not.toContain('Proche 11');
    expect(racine().querySelector('ts-pagination')).not.toBeNull();

    service.delier.and.resolveTo();
    service.lire.and.resolveTo({ ...VIDE, prochesLies: proches.slice(1) });
    await cliquer('Délier Proche 1');
    expect(texte()).toContain("Délier Proche 1 ? Le consentement de l'usager est révoqué");
    await cliquer('Oui, délier');

    expect(service.delier).toHaveBeenCalledOnceWith('u-1', 'c-1');
    expect(annonce()).toBe('Proche 1 n’est plus lié au dossier.');
  });

  it('lie un proche choisi parmi les comptes, dès trois lettres; exige un choix et une portée', async () => {
    await monter(VIDE);
    fiches.chercherDesProches.and.resolveTo([{ valeur: 'Marc Roy', libelle: 'Marc Roy', details: 'marc.roy' }]);
    await cliquer('Lier un proche déjà inscrit');

    await soumettre();
    expect(racine().querySelector('[role="alert"]')?.textContent).toContain('Choisissez un proche parmi les suggestions.');

    saisir('#portail-proche', 'mar');
    await attendre(320);
    await stable();
    expect(fiches.chercherDesProches).toHaveBeenCalledWith('mar');
    const option = racine().querySelector<HTMLElement>('[role="option"]')!;
    option.click();
    await stable();

    cocher('consultation', false);
    cocher('notifications', false);
    await soumettre();
    expect(racine().querySelector('[role="alert"]')?.textContent).toContain('Cochez au moins une autorisation.');

    cocher('saisie', true);
    service.lier.and.resolveTo({ consentement: 'c-9' });
    service.lire.and.resolveTo({ ...VIDE, prochesLies: [proche(9, { nom: 'Marc Roy', identifiant: 'marc.roy' })] });
    await soumettre();

    expect(service.lier).toHaveBeenCalledOnceWith('u-1', 'marc.roy',
      { consultation: false, saisie: true, notifications: false });
    expect(annonce()).toBe('Marc Roy est lié au dossier.');
    expect(racine().querySelector('form')).toBeNull();
    expect(texte()).toContain('Compte marc.roy');
  });

  it('un refus de liaison garde le formulaire ouvert; annuler le referme', async () => {
    await monter(VIDE);
    fiches.chercherDesProches.and.resolveTo([{ valeur: 'Marc Roy', libelle: 'Marc Roy', details: 'marc.roy' }]);
    await cliquer('Lier un proche déjà inscrit');
    saisir('#portail-proche', 'marc');
    await attendre(320);
    await stable();
    racine().querySelector<HTMLElement>('[role="option"]')!.click();
    await stable();
    service.lier.and.rejectWith(new Error('422'));

    await soumettre();
    expect(racine().querySelector('form')).not.toBeNull();

    await cliquer('Annuler');
    expect(racine().querySelector('form')).toBeNull();
  });

  it('invite un nouveau proche : nom exigé, code remis une fois, invitation listée et révocable', async () => {
    await monter(VIDE);
    await cliquer('Inviter un nouveau proche');

    await soumettre();
    expect(racine().querySelector('[role="alert"]')?.textContent).toContain('Inscrivez le nom du proche.');

    saisir('#portail-nom-du-proche', '  Julie Roy ');
    const enAttente = invitation({ identifiant: 'i-p', nature: 'PROCHE', nomDuProche: 'Julie Roy' });
    service.inviterUnProche.and.resolveTo({ ...remise(), invitation: enAttente });
    service.lire.and.resolveTo({ ...VIDE, invitationsDeProches: [enAttente] });
    await soumettre();

    expect(service.inviterUnProche).toHaveBeenCalledOnceWith('u-1', 'Julie Roy',
      { consultation: true, saisie: false, notifications: true });
    expect(texte()).toContain('Pour Julie Roy');
    expect(racine().querySelector('[data-code]')?.textContent).toBe('K7MQ 3PXW');

    service.revoquer.and.resolveTo();
    await cliquer("Révoquer l'invitation");
    expect(texte()).toContain("Révoquer l'invitation de Julie Roy ?");
    await cliquer('Oui, révoquer');
    expect(service.revoquer).toHaveBeenCalledOnceWith('u-1', 'i-p');
  });

  it('quitter l’écran efface le code affiché', async () => {
    await monter(VIDE);
    service.inviterLUsager.and.resolveTo(remise());
    await cliquer('Inviter au portail');
    expect(racine().querySelector('[data-code]')).not.toBeNull();

    const composant = fixture.componentInstance as unknown as { code: () => unknown };
    fixture.destroy();

    expect(composant.code()).toBeNull();
  });
});
