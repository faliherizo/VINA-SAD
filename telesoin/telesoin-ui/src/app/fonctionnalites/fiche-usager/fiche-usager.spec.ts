import { Component, input } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Horloge } from '../../noyau/horloge';
import { Notifications } from '../../noyau/notifications';
import { ConsigneDeSecurite, ServiceConsignes } from '../../partage/service-consignes';
import { EvaluationsRsipa } from './evaluations-rsipa';
import { FicheUsager } from './fiche-usager';
import { HeuresAutorisees } from './heures-autorisees';
import { MilieuDeVie } from './milieu-de-vie';
import { NamDeLaFiche } from './nam-de-la-fiche';
import { PortailDeLUsager } from './portail-de-l-usager';
import { RepresentationDeLUsager } from './representation-de-l-usager';
import { FicheUsager as Fiche, ListesDeLaFiche, ServiceFicheUsager } from './service-fiche-usager';

@Component({ selector: 'ts-milieu-de-vie', template: '<p class="milieu">{{ adresseDePrestation() }}</p>' })
class MilieuFactice {
  readonly usager = input('');
  readonly adresseDePrestation = input<string | null>(null);
}

@Component({ selector: 'ts-heures-autorisees', template: '' })
class HeuresFactices {
  readonly usager = input('');
}

@Component({ selector: 'ts-evaluations-rsipa', template: '' })
class EvaluationsFactices {
  readonly usager = input('');
}

@Component({ selector: 'ts-portail-de-l-usager', template: '<p class="portail">{{ usager() }}</p>' })
class PortailFactice {
  readonly usager = input('');
}

@Component({ selector: 'ts-representation-de-l-usager', template: '<p class="representation">{{ usager() }}</p>' })
class RepresentationFactice {
  readonly usager = input('');
}

@Component({ selector: 'ts-nam-de-la-fiche', template: '<span class="nam">{{ usager() }} {{ nam() }}</span>' })
class NamFactice {
  readonly usager = input('');
  readonly nam = input('');
}

const DOMICILE = { id: 't-dom', code: 'DOMICILE', libelle: 'Domicile', active: true };
const CHALET = { id: 't-cha', code: 'CHALET', libelle: 'Chalet', active: true };
const ENFANT = { id: 'l-enf', code: 'ENFANT', libelle: 'Enfant', active: true };
const A_JOINDRE = { id: 'r-joi', code: 'A_JOINDRE', libelle: 'Personne à joindre', active: true };
const ICLSC = { id: 's-icl', code: 'ICLSC', libelle: 'I-CLSC', active: true };

const FICHE: Fiche = {
  usager: 'u-1',
  identite: {
    nam: 'TREL48031216',
    namFormate: 'TREL-4803-1216',
    nom: 'Tremblay',
    prenom: 'Louise',
    nomAffichage: 'Tremblay, Louise',
    dateDeNaissance: '1948-03-12',
    telephone: '418-555-0100',
    courriel: null,
    source: 'SAISIE_MANUELLE',
    libelleSource: 'Saisie par l’équipe',
    creeA: '2026-11-01T15:00:00Z',
    creePar: 'agent',
  },
  version: 3,
  numeroDeDossier: null,
  langue: null,
  preferences: null,
  adresses: [
    {
      type: DOMICILE,
      adresseCivique: '12, rue des Érables',
      complement: null,
      municipalite: 'Gaspé',
      province: 'QC',
      codePostal: 'G4X 1A1',
      lieuDePrestation: true,
      indications: 'Entrée arrière',
    },
  ],
  personnesRessources: [{ nom: 'Julie Tremblay', lien: ENFANT, role: A_JOINDRE, telephone: '418-555-0101', courriel: null }],
  identifiantsSources: [{ systeme: ICLSC, valeur: '77' }],
};

const LISTES: ListesDeLaFiche = {
  langues: [{ id: 'fr', code: 'FR', libelle: 'Français', active: true }],
  typesDAdresse: [DOMICILE, CHALET],
  liens: [ENFANT],
  roles: [A_JOINDRE],
  systemes: [ICLSC],
};

function consigne(identifiant: string, plus: Partial<ConsigneDeSecurite> = {}): ConsigneDeSecurite {
  return {
    identifiant,
    usager: 'u-1',
    categorie: { id: 'c-1', code: 'ANIMAL', libelle: 'Animal', active: true },
    texte: `Chien à attacher (${identifiant})`,
    debut: '2026-11-01',
    fin: null,
    auteur: 'inf.roy',
    consigneeA: '2026-11-01T15:00:00Z',
    enVigueur: true,
    retiree: false,
    ...plus,
  };
}

/**
 * Onglet « Fiche » de l'espace de l'usager (critères 3.2 à 3.5; maquette E05, US-570) : la synthèse sans le nom ni
 * les liens que porte l'espace, le NAM confié à son composant masqué, plus d'allergies ni de problèmes de santé
 * répétés, et les gestes de la fiche — modifier, consigner, retirer une consigne — sous leurs permissions.
 */
describe('FicheUsager — onglet Fiche', () => {
  let service: jasmine.SpyObj<ServiceFicheUsager>;
  let consignes: jasmine.SpyObj<ServiceConsignes>;
  let notifications: jasmine.SpyObj<Notifications>;
  let permissions: Set<string>;
  let fixture: ComponentFixture<FicheUsager>;

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const texte = (): string => (racine().textContent ?? '').replace(/\s+/g, ' ');
  const bouton = (libelle: string): HTMLButtonElement =>
    [...racine().querySelectorAll('button')].find((candidat) => candidat.textContent?.trim() === libelle)!;

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((resolu) => setTimeout(resolu));
      fixture.detectChanges();
    }
  }

  async function ouvrir(): Promise<void> {
    fixture = TestBed.createComponent(FicheUsager);
    fixture.componentRef.setInput('identifiant', 'u-1');
    fixture.detectChanges();
    await stabiliser();
  }

  function soumettre(formulaire: Element): void {
    formulaire.dispatchEvent(new Event('submit'));
  }

  beforeEach(() => {
    permissions = new Set(['usager.fiches.modifier', 'usager.consignes.gerer', 'usager.consignes.consulter']);
    service = jasmine.createSpyObj<ServiceFicheUsager>('ServiceFicheUsager', ['fiche', 'listes', 'enregistrer', 'chercherDesProches']);
    service.fiche.and.resolveTo(FICHE);
    service.listes.and.resolveTo(LISTES);
    consignes = jasmine.createSpyObj<ServiceConsignes>('ServiceConsignes', ['consignes', 'categories', 'consigner', 'retirer']);
    consignes.consignes.and.resolveTo([consigne('k-1'), consigne('k-2', { retiree: true, enVigueur: false,
      retireePar: 'inf.roy', retireeA: '2026-11-20T15:00:00Z', motifDeRetrait: 'Animal parti' })]);
    consignes.categories.and.resolveTo([{ id: 'c-1', code: 'ANIMAL', libelle: 'Animal', active: true }]);
    notifications = jasmine.createSpyObj<Notifications>('Notifications', ['succes']);
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: ServiceFicheUsager, useValue: service },
        { provide: ServiceConsignes, useValue: consignes },
        { provide: Notifications, useValue: notifications },
        { provide: Horloge, useValue: { aujourdHui: () => '2026-12-01' } },
        {
          provide: ContexteUtilisateur,
          useValue: { possedeLaPermission: (permission: string) => permissions.has(permission) },
        },
      ],
    });
    TestBed.overrideComponent(FicheUsager, {
      remove: { imports: [MilieuDeVie, HeuresAutorisees, EvaluationsRsipa, NamDeLaFiche, PortailDeLUsager,
        RepresentationDeLUsager] },
      add: { imports: [MilieuFactice, HeuresFactices, EvaluationsFactices, NamFactice, PortailFactice,
        RepresentationFactice] },
    });
  });

  it('présente l’identité sans le nom ni les liens de l’espace, le NAM confié au composant qui le masque', async () => {
    await ouvrir();

    expect(racine().querySelector('h1')).withContext('le nom est le h1 du bandeau de l’espace').toBeNull();
    expect(racine().querySelector('nav')).withContext('le fil d’Ariane est celui de la coquille').toBeNull();
    expect(racine().querySelector('h2')!.textContent).toContain('Identité et coordonnées');
    expect(racine().querySelector('.nam')!.textContent).toBe('u-1 TREL48031216');
    expect(texte()).not.toContain('TREL-4803-1216');
    expect(texte()).toContain('Non indiqué');
    expect(texte()).toContain('Non attribué');
    const historique = racine().querySelector<HTMLAnchorElement>('a[href="/usagers/u-1/fiche/historique"]')!;
    expect(historique.textContent).toContain('Historique de la fiche');
    expect(racine().querySelector('a[href="/usagers/u-1/chronologie"]')).toBeNull();
    expect(racine().querySelector('ts-export-du-dossier')).withContext('l’export est à l’onglet Documents').toBeNull();
    expect(texte()).not.toContain('Allergies');
  });

  it('montre l’accès au portail à qui peut inviter (US-642), et à personne d’autre', async () => {
    await ouvrir();
    expect(racine().querySelector('.portail')).withContext('sans usager.comptes.inviter').toBeNull();
    expect(racine().querySelector('.representation')).withContext('US-646, sans usager.comptes.inviter').toBeNull();

    permissions.add('usager.comptes.inviter');
    await ouvrir();
    expect(racine().querySelector('.portail')?.textContent).toBe('u-1');
    expect(racine().querySelector('.representation')?.textContent).withContext('US-646').toBe('u-1');
  });

  it('lit la fiche SAD : langue, préférences, adresses, personnes-ressources, identifiants, lieu de prestation', async () => {
    await ouvrir();

    expect(texte()).toContain('Non indiquée');
    expect(texte()).toContain('Domicile');
    expect(texte()).toContain('Lieu de prestation');
    expect(texte()).toContain('12, rue des Érables, Gaspé (QC), G4X 1A1');
    expect(texte()).toContain('Entrée arrière');
    expect(texte()).toContain('Julie Tremblay');
    expect(texte()).toContain('Enfant · Personne à joindre');
    expect(texte()).toContain('418-555-0101');
    expect(texte()).toContain('I-CLSC : 77');
    expect(racine().querySelector('.milieu')!.textContent).toBe('12, rue des Érables, Gaspé (QC), G4X 1A1');
  });

  it('une fiche vide le dit, sans lieu de prestation proposé au milieu de vie', async () => {
    service.fiche.and.resolveTo({ ...FICHE, adresses: [], personnesRessources: [], identifiantsSources: [],
      langue: LISTES.langues[0], preferences: 'Le matin', numeroDeDossier: 'D-1' });
    await ouvrir();

    expect(texte()).toContain('Aucune adresse à la fiche.');
    expect(texte()).toContain('Aucune personne-ressource à la fiche.');
    expect(texte()).toContain('Aucun identifiant source à la fiche.');
    expect(texte()).toContain('Français');
    expect(texte()).toContain('Le matin');
    expect(racine().querySelector('.milieu')!.textContent).toBe('');
  });

  it('une fiche illisible dit « Fiche indisponible » et ramène aux usagers, sans lire les consignes', async () => {
    service.fiche.and.rejectWith(new Error('404'));
    await ouvrir();

    expect(texte()).toContain('Fiche indisponible');
    expect(texte()).toContain('ne peut pas être lue');
    expect(racine().querySelector('a[href="/registre-usagers"]')!.textContent).toContain('Revenir aux usagers');
    expect(consignes.consignes).not.toHaveBeenCalled();
  });

  it('modifie la fiche dans la carte : listes chargées une fois, groupes répétables, lieu unique, enregistrement', async () => {
    service.enregistrer.and.resolveTo({ ...FICHE, version: 4, preferences: 'Le matin' });
    await ouvrir();

    bouton('Modifier la fiche').click();
    await stabiliser();
    expect(service.listes).toHaveBeenCalledTimes(1);
    expect(racine().querySelector('#fiche-numero')).not.toBeNull();
    expect([...racine().querySelectorAll<HTMLOptionElement>('#adresse-type-0 option')].map((option) => option.textContent))
      .toEqual(['—', 'Domicile', 'Chalet']);

    bouton('Ajouter une adresse').click();
    bouton('Ajouter une personne-ressource').click();
    bouton('Ajouter un identifiant source').click();
    await stabiliser();
    expect(racine().querySelectorAll('[id^="adresse-civique-"]').length).toBe(2);
    expect(racine().querySelectorAll('input[id^="personne-nom-"]').length).toBe(2);
    expect(racine().querySelectorAll('[id^="source-valeur-"]').length).toBe(2);

    const lieux = racine().querySelectorAll<HTMLInputElement>('input[type="checkbox"]');
    lieux[1].click();
    await stabiliser();
    expect(lieux[0].checked).withContext('un seul lieu de prestation').toBeFalse();
    expect(lieux[1].checked).toBeTrue();
    lieux[1].click();
    await stabiliser();
    expect(lieux[0].checked).withContext('décocher ne recoche pas l’autre').toBeFalse();

    racine().querySelector<HTMLButtonElement>('[aria-label="Retirer l’adresse 2"]')!.click();
    racine().querySelector<HTMLButtonElement>('[aria-label="Retirer la personne-ressource 2"]')!.click();
    racine().querySelector<HTMLButtonElement>('[aria-label="Retirer l’identifiant source 2"]')!.click();
    await stabiliser();
    expect(racine().querySelectorAll('[id^="adresse-civique-"]').length).toBe(1);

    soumettre(racine().querySelector('form')!);
    await stabiliser();
    expect(service.enregistrer).toHaveBeenCalledWith('u-1', 3, jasmine.objectContaining({ numeroDeDossier: '' }));
    expect(racine().querySelector('#fiche-numero')).withContext('formulaire refermé').toBeNull();
    expect(notifications.succes).toHaveBeenCalledWith('Fiche enregistrée.');
    expect(racine().querySelector('[role="status"]')!.textContent).toContain('Fiche enregistrée.');
    expect(texte()).toContain('Le matin');

    bouton('Modifier la fiche').click();
    await stabiliser();
    expect(service.listes).withContext('les listes déjà lues servent de nouveau').toHaveBeenCalledTimes(1);
    bouton('Annuler').click();
    await stabiliser();
    expect(racine().querySelector('#fiche-numero')).toBeNull();
  });

  it('propose les proches qui ont un compte; le choisir reprend son adresse sans écraser un courriel saisi', async () => {
    service.chercherDesProches.and.resolveTo([
      { valeur: 'Paul Tremblay', libelle: 'Paul Tremblay', details: 'paul@exemple.ca' },
      { valeur: 'Paul Tremblay', libelle: 'Paul Tremblay', details: 'paul.tremblay' },
    ]);
    await ouvrir();
    bouton('Modifier la fiche').click();
    await stabiliser();

    const nom = racine().querySelector<HTMLInputElement>('input#personne-nom-0')!;
    const courriel = racine().querySelector<HTMLInputElement>('#personne-courriel-0')!;
    const choisir = async (rang: number): Promise<void> => {
      nom.value = 'pau';
      nom.dispatchEvent(new Event('input'));
      await new Promise((resolu) => setTimeout(resolu, 300));
      await stabiliser();
      racine().querySelectorAll<HTMLLIElement>('#personne-nom-0-suggestions [role="option"]')[rang].click();
      await stabiliser();
    };

    await choisir(1);
    expect(service.chercherDesProches).toHaveBeenCalledWith('pau');
    expect(nom.value).toBe('Paul Tremblay');
    expect(courriel.value).withContext('un identifiant qui n’est pas une adresse').toBe('');

    await choisir(0);
    expect(courriel.value).toBe('paul@exemple.ca');

    courriel.value = 'autre@exemple.ca';
    courriel.dispatchEvent(new Event('input'));
    await choisir(0);
    expect(courriel.value).withContext('le courriel saisi reste').toBe('autre@exemple.ca');
  });

  it('un refus d’enregistrement garde le formulaire ouvert; des listes illisibles laissent ce que la fiche retient', async () => {
    service.listes.and.rejectWith(new Error('panne'));
    service.enregistrer.and.rejectWith(new Error('409'));
    await ouvrir();

    bouton('Modifier la fiche').click();
    await stabiliser();
    expect([...racine().querySelectorAll<HTMLOptionElement>('#adresse-type-0 option')].map((option) => option.textContent))
      .toEqual(['—', 'Domicile']);

    soumettre(racine().querySelector('form')!);
    await stabiliser();
    expect(racine().querySelector('#fiche-numero')).not.toBeNull();
    expect(notifications.succes).not.toHaveBeenCalled();
  });

  it('sans la permission de modifier ni de gérer les consignes, la fiche se lit seulement', async () => {
    permissions = new Set(['usager.consignes.consulter']);
    await ouvrir();

    expect(bouton('Modifier la fiche')).toBeUndefined();
    expect(bouton('Ajouter une consigne')).toBeUndefined();
    expect(bouton('Retirer')).toBeUndefined();
    expect(texte()).toContain('Chien à attacher (k-1)');
  });

  it('sans la permission de lire les consignes, aucune n’est demandée', async () => {
    permissions = new Set();
    await ouvrir();

    expect(consignes.consignes).not.toHaveBeenCalled();
    expect(texte()).toContain('Aucune consigne de sécurité au dossier.');
  });

  it('dit chaque consigne en clair, la retirée avec son motif; une lecture en échec n’en montre aucune', async () => {
    await ouvrir();

    expect(texte()).toContain('Chien à attacher (k-1)');
    expect(texte()).toContain('Animal parti');
    expect(racine().querySelectorAll('[aria-label^="Retirer la consigne"]').length).withContext('pas la retirée').toBe(1);

    consignes.consignes.and.rejectWith(new Error('panne'));
    bouton('Ajouter une consigne').click();
    await stabiliser();
    consignes.consigner.and.resolveTo(consigne('k-3'));
    soumettre(racine().querySelector('form')!);
    await stabiliser();
    expect(texte()).toContain('Aucune consigne de sécurité au dossier.');
  });

  it('ajoute une consigne dans sa carte, datée du jour, puis relit les consignes', async () => {
    consignes.consigner.and.resolveTo(consigne('k-3'));
    await ouvrir();

    bouton('Ajouter une consigne').click();
    await stabiliser();
    expect(racine().querySelector<HTMLInputElement>('#consigne-debut')!.value).toBe('2026-12-01');
    expect([...racine().querySelectorAll<HTMLOptionElement>('#consigne-categorie option')].map((option) => option.textContent))
      .toEqual(['—', 'Animal']);
    expect(bouton('Ajouter une consigne')).withContext('le formulaire remplace le bouton').toBeUndefined();

    soumettre(racine().querySelector('form')!);
    await stabiliser();
    expect(consignes.consigner).toHaveBeenCalledWith('u-1', jasmine.objectContaining({ debut: '2026-12-01' }));
    expect(consignes.consignes).toHaveBeenCalledTimes(2);
    expect(notifications.succes).toHaveBeenCalledWith('Consigne de sécurité enregistrée.');
    expect(racine().querySelector('#consigne-texte')).toBeNull();
  });

  it('une consigne refusée garde la saisie; des catégories illisibles laissent la liste vide; « Annuler » referme', async () => {
    consignes.categories.and.rejectWith(new Error('panne'));
    consignes.consigner.and.rejectWith(new Error('400'));
    await ouvrir();

    bouton('Ajouter une consigne').click();
    await stabiliser();
    expect(racine().querySelectorAll('#consigne-categorie option').length).toBe(1);
    soumettre(racine().querySelector('form')!);
    await stabiliser();
    expect(racine().querySelector('#consigne-texte')).not.toBeNull();

    bouton('Annuler').click();
    await stabiliser();
    expect(racine().querySelector('#consigne-texte')).toBeNull();
  });

  it('retire une consigne avec son motif, sous la consigne; le même bouton referme le motif', async () => {
    consignes.retirer.and.resolveTo();
    await ouvrir();
    const retirer = racine().querySelector<HTMLButtonElement>('[aria-label="Retirer la consigne « Chien à attacher (k-1) »"]')!;

    retirer.click();
    await stabiliser();
    expect(retirer.getAttribute('aria-expanded')).toBe('true');
    retirer.click();
    await stabiliser();
    expect(retirer.getAttribute('aria-expanded')).toBe('false');
    expect(racine().querySelector('#motif-k-1')).toBeNull();

    retirer.click();
    await stabiliser();
    const motif = racine().querySelector<HTMLInputElement>('#motif-k-1')!;
    motif.value = 'Animal parti';
    motif.dispatchEvent(new Event('input'));
    soumettre(motif.closest('form')!);
    await stabiliser();
    expect(consignes.retirer).toHaveBeenCalledWith('u-1', 'k-1', 'Animal parti');
    expect(notifications.succes).toHaveBeenCalledWith('Consigne de sécurité retirée.');
    expect(racine().querySelector('#motif-k-1')).toBeNull();
  });

  it('un retrait refusé laisse le motif ouvert; « Annuler » le referme', async () => {
    consignes.retirer.and.rejectWith(new Error('400'));
    await ouvrir();

    racine().querySelector<HTMLButtonElement>('[aria-label="Retirer la consigne « Chien à attacher (k-1) »"]')!.click();
    await stabiliser();
    soumettre(racine().querySelector('#motif-k-1')!.closest('form')!);
    await stabiliser();
    expect(racine().querySelector('#motif-k-1')).not.toBeNull();

    bouton('Annuler').click();
    await stabiliser();
    expect(racine().querySelector('#motif-k-1')).toBeNull();
  });
});
