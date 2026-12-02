import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { CriteresDeRecherche, ServiceFicheUsager, UsagerTrouve } from '../fonctionnalites/fiche-usager/service-fiche-usager';
import { Page } from '../partage/modeles-pagination';
import { EtatDeLaCoquille } from './etat-de-la-coquille';
import { RechercheDUsager } from './recherche-d-usager';

function usager(identifiant: string, nomAffichage: string, numeroDeDossier: string | null = null): UsagerTrouve {
  return { identifiant, nomAffichage, namFormate: 'TREL 4103 0212', dateDeNaissance: '1941-03-02', numeroDeDossier };
}

function page(elements: readonly UsagerTrouve[], total = elements.length): Page<UsagerTrouve> {
  return { elements, numeroPage: 0, taillePage: 25, total };
}

/** US-568 : la recherche d'usager globale de la barre, boîte combinée au clavier (critère 3.3). */
describe('Recherche d’usager de la barre', () => {
  let fixture: ComponentFixture<RechercheDUsager>;
  let rechercher: jasmine.Spy<(criteres: CriteresDeRecherche, page?: number) => Promise<Page<UsagerTrouve>>>;
  let naviguer: jasmine.Spy;
  let etat: EtatDeLaCoquille;

  const element = () => fixture.nativeElement as HTMLElement;
  const champ = () => element().querySelector<HTMLInputElement>('#recherche-usager')!;
  const options = () => [...element().querySelectorAll<HTMLElement>('[role="option"]')];
  const statut = () => element().querySelector('[role="status"]')!.textContent!.trim();

  async function attendre(ms = 0): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, ms));
    fixture.detectChanges();
  }

  /** Saisit le terme, puis laisse passer le délai de frappe et la réponse. */
  async function saisir(terme: string): Promise<void> {
    champ().value = terme;
    champ().dispatchEvent(new Event('input'));
    fixture.detectChanges();
    await attendre(300);
    await attendre();
  }

  function touche(key: string, options: KeyboardEventInit = {}): KeyboardEvent {
    const evenement = new KeyboardEvent('keydown', { key, bubbles: true, cancelable: true, ...options });
    champ().dispatchEvent(evenement);
    fixture.detectChanges();
    return evenement;
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [RechercheDUsager],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]), EtatDeLaCoquille],
    });
    rechercher = spyOn(TestBed.inject(ServiceFicheUsager), 'rechercher');
    naviguer = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    etat = TestBed.inject(EtatDeLaCoquille);
    fixture = TestBed.createComponent(RechercheDUsager);
    fixture.detectChanges();
  });

  it('est une boîte combinée nommée, reliée à sa liste et à son indication', () => {
    expect(champ().getAttribute('role')).toBe('combobox');
    expect(champ().getAttribute('aria-controls')).toBe('recherche-usager-resultats');
    expect(champ().getAttribute('aria-expanded')).toBe('false');
    expect(element().querySelector('label[for="recherche-usager"]')?.textContent?.trim()).toBe('Rechercher un usager');
    expect(element().querySelector('#recherche-usager-indication')?.textContent).toContain('Ctrl+K');
    expect(champ().placeholder).toContain('Ctrl+K');
  });

  it('cherche par nom après la frappe, liste les usagers et dit la lecture retenue', async () => {
    rechercher.and.resolveTo(page([usager('u1', 'Louise Tremblay', 'D-12'), usager('u2', 'Paul Tremblay')]));
    await saisir('Tremblay');

    expect(rechercher).toHaveBeenCalledOnceWith(jasmine.objectContaining({ nom: 'Tremblay' }));
    expect(options().map((option) => option.querySelector('strong')?.textContent)).toEqual(['Louise Tremblay', 'Paul Tremblay']);
    expect(options()[0].textContent).toContain('Né(e) le 1941-03-02 · NAM TREL 4103 0212 · Dossier D-12');
    expect(options()[1].textContent).not.toContain('Dossier');
    expect(champ().getAttribute('aria-expanded')).toBe('true');
    expect(statut()).toBe('2 usagers trouvés, par nom. Flèches pour choisir, Entrée pour ouvrir.');
  });

  it('parcourt les résultats aux flèches par l’option active, et ouvre l’usager choisi à Entrée', async () => {
    rechercher.and.resolveTo(page([usager('u1', 'Louise Tremblay'), usager('u2', 'Paul Tremblay')]));
    await saisir('Tremblay');

    expect(touche('ArrowDown').defaultPrevented).toBeTrue();
    expect(champ().getAttribute('aria-activedescendant')).toBe('recherche-usager-option-0');
    expect(options()[0].getAttribute('aria-selected')).toBe('true');
    touche('ArrowDown');
    touche('ArrowDown');
    expect(champ().getAttribute('aria-activedescendant')).toBe('recherche-usager-option-0');
    touche('ArrowUp');
    expect(champ().getAttribute('aria-activedescendant')).toBe('recherche-usager-option-1');
    await attendre();

    expect(touche('Enter').defaultPrevented).toBeTrue();
    expect(naviguer).toHaveBeenCalledOnceWith(['/usagers', 'u2', 'fiche']);
    expect(champ().value).toBe('');
    expect(champ().getAttribute('aria-expanded')).toBe('false');
  });

  it('commence par la dernière option à la flèche vers le haut; sans résultat, les flèches et Entrée ne font rien', async () => {
    touche('ArrowDown');
    expect(champ().hasAttribute('aria-activedescendant')).toBeFalse();
    expect(touche('Enter').defaultPrevented).toBeFalse();

    rechercher.and.resolveTo(page([usager('u1', 'A'), usager('u2', 'B'), usager('u3', 'C')]));
    await saisir('Tremblay');
    touche('ArrowUp');
    expect(champ().getAttribute('aria-activedescendant')).toBe('recherche-usager-option-2');
    touche('Tab');
    expect(naviguer).not.toHaveBeenCalled();
  });

  it('ouvre d’Entrée le seul usager trouvé, ou celui qu’on clique', async () => {
    rechercher.and.resolveTo(page([usager('u1', 'Louise Tremblay')]));
    await saisir('Tremblay');
    expect(statut()).toBe('1 usager trouvé, par nom. Flèches pour choisir, Entrée pour ouvrir.');
    touche('Enter');
    expect(naviguer).toHaveBeenCalledWith(['/usagers', 'u1', 'fiche']);

    await saisir('Tremblay');
    const option = options()[0];
    const appui = new MouseEvent('mousedown', { cancelable: true });
    option.dispatchEvent(appui);
    expect(appui.defaultPrevented).withContext('le focus reste dans le champ').toBeTrue();
    option.click();
    expect(naviguer).toHaveBeenCalledTimes(2);
  });

  it('referme la liste à Échap, puis efface la saisie au second Échap', async () => {
    rechercher.and.resolveTo(page([usager('u1', 'Louise Tremblay'), usager('u2', 'Paul')]));
    await saisir('Tremblay');
    const echap = touche('Escape');
    expect(champ().getAttribute('aria-expanded')).toBe('false');
    expect(champ().value).toBe('Tremblay');

    touche('Escape');
    expect(champ().value).toBe('');
    expect(statut()).toBe('');
    expect(echap.defaultPrevented).toBeFalse();
  });

  it('referme la liste quand le champ perd le focus', async () => {
    rechercher.and.resolveTo(page([usager('u1', 'Louise Tremblay'), usager('u2', 'Paul')]));
    await saisir('Tremblay');
    champ().dispatchEvent(new Event('blur'));
    fixture.detectChanges();
    expect(champ().getAttribute('aria-expanded')).toBe('false');
  });

  it('lit deux mots dans les deux ordres, réunit les résultats et compte ceux qu’elle ne montre pas', async () => {
    const huit = Array.from({ length: 8 }, (_, rang) => usager(`u${rang}`, `Usager ${rang}`));
    rechercher.and.returnValues(Promise.resolve(page(huit, 30)), Promise.resolve(page([huit[0], usager('u9', 'Autre')])));
    await saisir('Louise Tremblay');

    expect(rechercher).toHaveBeenCalledTimes(2);
    expect(rechercher.calls.argsFor(0)[0]).toEqual(jasmine.objectContaining({ prenom: 'Louise', nom: 'Tremblay' }));
    expect(rechercher.calls.argsFor(1)[0]).toEqual(jasmine.objectContaining({ nom: 'Louise', prenom: 'Tremblay' }));
    expect(options().length).toBe(8);
    expect(element().querySelector('.recherche__autres')?.textContent).toContain('23 autres');
    expect(statut()).toContain('9 usagers trouvés, par prénom et nom');
  });

  it('dit qu’aucun usager ne correspond, qu’il faut deux caractères, ou que la recherche a échoué', async () => {
    rechercher.and.resolveTo(page([]));
    await saisir('1941-03-02');
    expect(statut()).toBe('Aucun usager ne correspond, par date de naissance.');
    expect(champ().getAttribute('aria-expanded')).toBe('false');

    await saisir('T');
    expect(statut()).toBe('Saisissez au moins deux caractères.');
    await saisir('   ');
    expect(statut()).toBe('');

    rechercher.and.rejectWith(new Error('panne'));
    await saisir('TREL41030212');
    expect(statut()).toBe('La recherche n’a pas abouti. Réessayez dans un instant.');
  });

  it('écarte la réponse d’une recherche dépassée par la frappe suivante', async () => {
    let repondreALaPremiere: (reponse: Page<UsagerTrouve>) => void = () => undefined;
    let echouerLaPremiere: (motif: Error) => void = () => undefined;
    rechercher.and.returnValues(
      new Promise((resolution) => (repondreALaPremiere = resolution)),
      Promise.resolve(page([usager('u2', 'Gagnon')])),
      new Promise((_, rejet) => (echouerLaPremiere = rejet)),
      Promise.resolve(page([usager('u3', 'Roy')])),
    );
    await saisir('Tremblay');
    await saisir('Gagnon');
    repondreALaPremiere(page([usager('u1', 'Tremblay')]));
    await attendre();
    expect(options().map((option) => option.querySelector('strong')?.textContent)).toEqual(['Gagnon']);

    await saisir('Lavoie');
    await saisir('Roy');
    echouerLaPremiere(new Error('trop tard'));
    await attendre();
    expect(statut()).toContain('1 usager trouvé');
  });

  it('se déplie au raccourci Ctrl+K ou ⌘K et porte le focus dans le champ', async () => {
    const raccourci = new KeyboardEvent('keydown', { key: 'k', ctrlKey: true, cancelable: true });
    document.dispatchEvent(raccourci);
    expect(raccourci.defaultPrevented).toBeTrue();
    expect(etat.recherche()).toBeTrue();
    await attendre();
    expect(document.activeElement).toBe(champ());

    etat.replierLaRecherche();
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'K', metaKey: true }));
    expect(etat.recherche()).toBeTrue();
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'k' }));
    expect(etat.recherche()).toBeTrue();
  });

  it('sur téléphone, s’ouvre par son bouton et se referme par « Fermer la recherche » ou par Échap, en rendant le focus', async () => {
    const ouvrir = element().querySelector<HTMLButtonElement>('.recherche__ouvrir')!;
    expect(ouvrir.getAttribute('aria-expanded')).toBe('false');
    ouvrir.click();
    fixture.detectChanges();
    expect(ouvrir.getAttribute('aria-expanded')).toBe('true');
    expect(element().classList).toContain('recherche--depliee');

    // Le bouton n'est affiché que sous 600 px : on vérifie que le focus lui est rendu, non qu'il le garde.
    const focaliser = spyOn(ouvrir, 'focus');
    element().querySelector<HTMLButtonElement>('.recherche__fermer')!.click();
    fixture.detectChanges();
    expect(etat.recherche()).toBeFalse();
    await attendre();
    expect(focaliser).toHaveBeenCalled();

    etat.deplierLaRecherche();
    touche('Escape');
    expect(etat.recherche()).toBeFalse();
  });
});
