import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { computed, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Administration } from './administration';
import { ServiceComptes, VueCompte } from './service-comptes';
import { ServiceLiaisonsEntra } from './service-liaisons-entra';

/** Double des liaisons Entra ID préparées (ADR-0261) : la liste en attente est réglée par chaque essai. */
class ServiceLiaisonsEntraDouble {
  readonly comptesEnAttente = signal<readonly string[]>([]);
  readonly charger = jasmine.createSpy('charger').and.resolveTo();
  readonly consulter = jasmine.createSpy('consulter').and.resolveTo({
    compte: 'inf.gagnon', emetteur: 'https://idp', liee: true, lieeLe: '2026-12-13T14:00:00Z', preparee: null,
  });
  estEnAttente(compte: string): boolean {
    return this.comptesEnAttente().includes(compte);
  }
}

/** Double du service : la liste est un signal que chaque essai règle, chaque geste un espion. */
class ServiceComptesDouble {
  readonly liste = signal<readonly VueCompte[]>([]);
  readonly chargement = signal(false);
  readonly comptes = this.liste.asReadonly();
  readonly enChargement = this.chargement.asReadonly();
  readonly actifs = computed(() => this.liste().filter((compte) => compte.actif).length);
  readonly charger = jasmine.createSpy('charger').and.resolveTo();
  readonly creer = jasmine.createSpy('creer').and.resolveTo(true);
  readonly desactiver = jasmine.createSpy('desactiver').and.resolveTo();
  readonly reactiver = jasmine.createSpy('reactiver').and.resolveTo();
  readonly reinitialiser = jasmine.createSpy('reinitialiser').and.resolveTo();
  readonly retirerLeSecondFacteur = jasmine.createSpy('retirerLeSecondFacteur').and.resolveTo();
  readonly enoncesDeRecuperation = jasmine.createSpy('enoncesDeRecuperation').and.resolveTo([]);
  readonly verifierLIdentite = jasmine.createSpy('verifierLIdentite').and.resolveTo(true);
  readonly semblables = jasmine.createSpy('semblables').and.callFake((saisie: string) =>
    this.liste().filter((compte) => compte.nomAffichage.toLowerCase().includes(saisie.toLowerCase())),
  );
  homonyme(nom: string): VueCompte | undefined {
    return this.liste().find((compte) => compte.nomAffichage === nom);
  }
}

const compte = (identifiant: string, nomAffichage: string, roles: string[], etat: Partial<VueCompte> = {}): VueCompte => ({
  identifiant,
  nomAffichage,
  etablissement: 'SQ-CN',
  roles,
  actif: true,
  verrouille: false,
  motDePasseAChanger: false,
  ...etat,
});

/**
 * Comptes de l'établissement. US-641 (ADR-0244) : le rôle d'usager n'est pas offert, et l'écran dit par où ce compte
 * s'ouvre; le reste de l'écran (ouverture, dépannage, vérification d'identité) est éprouvé sur un double du service.
 */
describe('Administration des comptes', () => {
  let service: ServiceComptesDouble;
  let liaisons: ServiceLiaisonsEntraDouble;
  let fixture: ComponentFixture<Administration>;
  let page: HTMLElement;
  const tic = () => new Promise((resolve) => setTimeout(resolve, 0));

  function ouvrir(...comptes: VueCompte[]): void {
    service.liste.set(comptes);
    fixture = TestBed.createComponent(Administration);
    fixture.detectChanges();
    page = fixture.nativeElement as HTMLElement;
  }

  function saisir(selecteur: string, valeur: string): void {
    const champ = page.querySelector<HTMLInputElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  function bouton(texte: string): HTMLButtonElement {
    return [...page.querySelectorAll<HTMLButtonElement>('button')].find((b) => b.textContent?.includes(texte))!;
  }

  function cases(): HTMLInputElement[] {
    return [...page.querySelectorAll<HTMLInputElement>('fieldset.roles input[type="checkbox"]')];
  }

  beforeEach(() => {
    service = new ServiceComptesDouble();
    liaisons = new ServiceLiaisonsEntraDouble();
    TestBed.configureTestingModule({
      imports: [Administration],
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: ServiceComptes, useValue: service },
        { provide: ServiceLiaisonsEntra, useValue: liaisons }],
    });
    TestBed.inject(ContexteUtilisateur).definir({
      identifiant: 'admin.capitale', nomAffichage: 'Administratrice', etablissement: 'SQ-CN',
      nomEtablissement: 'CIUSSS de la Capitale-Nationale', roles: ['ROLE_TS_ADMINISTRATION'],
    });
  });

  it('n’offre ni le rôle d’usager ni celui d’exploitant, et dit par où s’ouvre le compte d’un usager', () => {
    ouvrir();

    const libelles = [...page.querySelectorAll('fieldset.roles label.role')].map((l) => l.textContent?.trim());
    expect(libelles.length).toBe(8);
    expect(libelles.join(' ')).not.toMatch(/usager|exploitation/i);
    const note = page.querySelector('#usager-par-invitation');
    expect(note?.textContent).toContain('invitation à usage unique');
    expect(page.querySelector('fieldset.roles')?.getAttribute('aria-describedby'))
      .withContext('la note est annoncée avec les habilitations').toBe('usager-par-invitation');
    expect(page.querySelector('.ts-entete-page__precision')?.textContent).toContain('CIUSSS de la Capitale-Nationale');
    expect(service.charger).toHaveBeenCalled();
  });

  it('ouvre un compte une fois le formulaire complet, puis le vide; un refus le garde', async () => {
    ouvrir();
    const ouvrirLeCompte = () => bouton('Ouvrir le compte');
    expect(ouvrirLeCompte().disabled).toBeTrue();

    saisir('#identifiant', '  inf.roy ');
    saisir('#nom-affiche', 'Anne Roy');
    saisir('#mot-de-passe', 'Provisoire-2026!');
    expect(ouvrirLeCompte().disabled).withContext('sans habilitation').toBeTrue();
    cases()[0].click();
    cases()[1].click();
    cases()[1].click();
    fixture.detectChanges();
    expect(ouvrirLeCompte().disabled).toBeFalse();

    service.creer.and.resolveTo(false);
    ouvrirLeCompte().click();
    await tic();
    fixture.detectChanges();
    expect(service.creer).toHaveBeenCalledWith('inf.roy', 'Anne Roy', ['ROLE_TS_INTERVENANT'], 'Provisoire-2026!');
    expect(page.querySelector<HTMLInputElement>('#identifiant')!.value).withContext('refusé : rien ne s’efface')
      .toBe('  inf.roy ');

    service.creer.and.resolveTo(true);
    ouvrirLeCompte().click();
    await tic();
    fixture.detectChanges();
    expect(page.querySelector<HTMLInputElement>('#identifiant')!.value).toBe('');
    expect(page.querySelector<HTMLInputElement>('#mot-de-passe')!.value).toBe('');
    expect(cases().some((c) => c.checked)).toBeFalse();
  });

  it('avertit d’un homonyme et propose les comptes semblables dès la saisie du nom', async () => {
    ouvrir(compte('inf.gagnon', 'Émilie Gagnon', ['ROLE_TS_INTERVENANT']),
      compte('inf.roy', 'Anne Roy', ['ROLE_TS_INTERVENANT'], { actif: false }));

    saisir('#nom-affiche', 'Émilie Gagnon');
    expect(page.querySelector('.homonyme')?.textContent).toContain('inf.gagnon');

    const composant = fixture.componentInstance as unknown as {
      chercherDesComptesSemblables: (s: string) => Promise<readonly { details?: string }[]>;
    };
    const ouvert = await composant.chercherDesComptesSemblables('gagnon');
    const ferme = await composant.chercherDesComptesSemblables('roy');
    expect(ouvert[0].details).toContain('inf.gagnon');
    expect(ferme[0].details).toContain('Compte fermé');
  });

  it('montre le chargement, puis l’absence de compte', () => {
    service.chargement.set(true);
    ouvrir();
    expect(page.querySelector('.ts-squelette')).not.toBeNull();

    service.chargement.set(false);
    fixture.detectChanges();
    expect(page.querySelector('.vide')).not.toBeNull();
  });

  it('liste les comptes, leurs habilitations et leur état; ferme, rouvre et désarme le second facteur', () => {
    ouvrir(compte('inf.gagnon', 'Émilie Gagnon', ['ROLE_TS_INTERVENANT', 'ROLE_TS_PARC'], { verrouille: true }),
      compte('louise.tremblay', 'Louise Tremblay', ['ROLE_TS_USAGER'], { actif: false }));

    const lignes = [...page.querySelectorAll('tbody tr')];
    expect(lignes.length).toBe(2);
    expect(lignes[0].querySelector('.habilitations')?.textContent).toBe('Intervenant clinique, Gestion du parc');
    expect(lignes[0].textContent).toContain('Verrouillé');
    expect(lignes[1].querySelector('.habilitations')?.textContent)
      .withContext('un rôle hors de l’écran (compte de démonstration) se montre par son code').toBe('ROLE_TS_USAGER');
    expect(lignes[1].textContent).toContain('Fermé');

    bouton('Fermer').click();
    bouton('Rouvrir').click();
    bouton('Désarmer le second facteur').click();
    expect(service.desactiver).toHaveBeenCalledWith('inf.gagnon');
    expect(service.reactiver).toHaveBeenCalledWith('louise.tremblay');
    expect(service.retirerLeSecondFacteur).toHaveBeenCalledWith('inf.gagnon');
  });

  it('réinitialise un mot de passe dans un dialogue, qui se referme ensuite', async () => {
    ouvrir(compte('inf.gagnon', 'Émilie Gagnon', ['ROLE_TS_INTERVENANT']));

    bouton('Réinitialiser…').click();
    fixture.detectChanges();
    expect(page.querySelector('.reinitialisation__forme')).not.toBeNull();
    const soumettre = page.querySelector<HTMLButtonElement>('.reinitialisation__forme button[type="submit"]')!;
    expect(soumettre.disabled).toBeTrue();

    saisir('#mdp-reinitialisation', 'Nouveau-Provisoire-1');
    expect(soumettre.disabled).toBeFalse();
    page.querySelector<HTMLFormElement>('.reinitialisation__forme')!.dispatchEvent(new Event('submit'));
    await tic();
    fixture.detectChanges();
    expect(service.reinitialiser).toHaveBeenCalledWith('inf.gagnon', 'Nouveau-Provisoire-1');
    expect(page.querySelector('.reinitialisation__forme')).toBeNull();

    bouton('Réinitialiser…').click();
    fixture.detectChanges();
    bouton('Réinitialiser…').click();
    fixture.detectChanges();
    expect(page.querySelector('.reinitialisation__forme')).withContext('le même bouton referme').toBeNull();

    bouton('Réinitialiser…').click();
    fixture.detectChanges();
    const composant = fixture.componentInstance as unknown as { fermerLaReinitialisation: () => void };
    composant.fermerLaReinitialisation();
    fixture.detectChanges();
    expect(page.querySelector('.reinitialisation__forme')).toBeNull();
  });

  it('vérifie l’identité par les questions de récupération, et oublie les réponses à la fermeture', async () => {
    ouvrir(compte('inf.gagnon', 'Émilie Gagnon', ['ROLE_TS_INTERVENANT']));

    bouton("Vérifier l'identité…").click();
    await tic();
    fixture.detectChanges();
    expect(page.textContent).toContain("n'a pas rédigé de questions");

    service.enoncesDeRecuperation.and.resolveTo(['Ville natale ?', 'Premier animal ?']);
    bouton("Vérifier l'identité…").click();
    await tic();
    fixture.detectChanges();
    saisir('#reponse-0', 'Québec');
    saisir('#reponse-1', 'Pixel');
    page.querySelector<HTMLFormElement>('form.verification')!.dispatchEvent(new Event('submit'));
    await tic();
    fixture.detectChanges();
    expect(service.verifierLIdentite).toHaveBeenCalledWith('inf.gagnon', ['Québec', 'Pixel']);
    expect(page.textContent).toContain('Les réponses concordent');

    service.verifierLIdentite.and.resolveTo(false);
    page.querySelector<HTMLFormElement>('form.verification')!.dispatchEvent(new Event('submit'));
    await tic();
    fixture.detectChanges();
    expect(page.textContent).toContain('ne concordent pas');

    const composant = fixture.componentInstance as unknown as {
      fermerLaVerification: () => void;
      reponsesDeVerification: () => readonly string[];
    };
    composant.fermerLaVerification();
    fixture.detectChanges();
    expect(composant.reponsesDeVerification()).toEqual([]);
    expect(page.querySelector('form.verification')).toBeNull();
  });

  it('ADR-0261 — signale la liaison Entra ID en attente et ouvre sa préparation dans un dialogue', async () => {
    liaisons.comptesEnAttente.set(['inf.gagnon']);
    ouvrir(compte('inf.gagnon', 'Émilie Gagnon', ['ROLE_TS_INTERVENANT']),
      compte('inf.roy', 'Anne Roy', ['ROLE_TS_INTERVENANT']));
    expect(liaisons.charger).toHaveBeenCalled();

    const lignes = [...page.querySelectorAll('tbody tr')];
    expect(lignes[0].textContent).toContain('Liaison Entra ID en attente');
    expect(lignes[1].textContent).not.toContain('Liaison Entra ID en attente');

    const ouvrirLaLiaison = [...lignes[0].querySelectorAll<HTMLButtonElement>('button')]
      .find((b) => b.textContent?.includes('Liaison Entra ID'))!;
    expect(ouvrirLaLiaison.textContent).withContext('le bouton nomme le compte').toContain('inf.gagnon');
    ouvrirLaLiaison.click();
    fixture.detectChanges();
    await tic();
    fixture.detectChanges();
    expect(liaisons.consulter).toHaveBeenCalledWith('inf.gagnon');
    expect(page.querySelector('ts-liaison-entra')?.textContent).toContain('Il n’y a rien à préparer');

    const composant = fixture.componentInstance as unknown as { liaisonOuverte: { set(v: string | null): void } };
    composant.liaisonOuverte.set(null);
    fixture.detectChanges();
    expect(page.querySelector('ts-liaison-entra')).toBeNull();
  });
});
