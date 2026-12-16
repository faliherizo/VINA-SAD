import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { LibellesDeLInterface } from './libelles-de-l-interface';

/** Libellés de l'interface (critère 1.2, ADR-0087) : chercher, renommer, revenir au livré, historique. */
describe('Écran des libellés de l’interface', () => {
  let fixture: ComponentFixture<LibellesDeLInterface>;
  let http: HttpTestingController;
  const racine = urlApi('/api/administration/libelles');
  const effectifs = urlApi('/api/interface/libelles');
  const MENU = 'navigation.administration.libelle';
  const BANDEAU = 'coquille.environnement.bandeau';
  const menu = {
    cle: MENU,
    traductions: [
      { langue: 'en', livre: 'Administration', surcharge: 'Management', auteur: 'admin', saisieA: '2026-11-24T17:00:00Z', parametres: [] },
      { langue: 'fr', livre: 'Administration', surcharge: null, auteur: null, saisieA: null, parametres: [] },
    ],
  };
  const bandeau = {
    cle: BANDEAU,
    traductions: [
      { langue: 'fr', livre: 'Environnement de {{environnement}}', surcharge: null, auteur: null, saisieA: null, parametres: ['environnement'] },
      { langue: 'xx', livre: '{{environnement}}', surcharge: null, auteur: null, saisieA: null, parametres: ['environnement'] },
    ],
  };

  const page = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const texte = (): string => page().textContent ?? '';
  const bouton = (debut: string, rang = 0): HTMLButtonElement =>
    Array.from(page().querySelectorAll<HTMLButtonElement>('button')).filter((un) => un.textContent!.trim().startsWith(debut))[rang]!;
  const ecran = (): Record<string, (...args: never[]) => unknown> => fixture.componentInstance as never;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  async function servirLaListe(liste: object[] = [menu, bandeau]): Promise<void> {
    http.expectOne((requete) => requete.url === racine).flush(liste);
    await stabiliser();
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({
      imports: [LibellesDeLInterface],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(LibellesDeLInterface);
    fixture.detectChanges();
    expect(texte()).toContain('Chargement…');
    await servirLaListe();
  });

  afterEach(() => http.verify());

  it('montre chaque clé, le livré et la surcharge par langue, et les paramètres à garder', () => {
    expect(texte()).toContain('2 libellés.');
    expect(texte()).toContain(MENU);
    expect(texte()).toContain('Votre libellé : Management');
    expect(texte()).toContain('Aucune surcharge : le libellé livré s’affiche.');
    expect(texte()).toContain('Paramètres à garder : {{environnement}}');
    expect(texte()).toContain('xx');
    expect(page().querySelector('h2')!.textContent).toContain('Administration');
    expect(bouton('Revenir au libellé livré')).toBeTruthy();
  });

  it('une surcharge omise par le serveur vaut aucune surcharge : ni tiret, ni retour proposé', async () => {
    const champ = page().querySelector<HTMLInputElement>('#recherche-libelle')!;
    champ.value = 'x';
    champ.dispatchEvent(new Event('input'));
    champ.closest('form')!.dispatchEvent(new Event('submit'));
    await servirLaListe([{ cle: MENU, traductions: [{ langue: 'fr', livre: 'Administration', parametres: [] }] }]);
    expect(texte()).not.toContain('Votre libellé :');
    expect(texte()).toContain('Aucune surcharge : le libellé livré s’affiche.');
    expect(bouton('Revenir au libellé livré')).toBeUndefined();
  });

  it('cherche sur le serveur, et dit quand rien ne correspond', async () => {
    const champ = page().querySelector<HTMLInputElement>('#recherche-libelle')!;
    champ.value = ' gestion ';
    champ.dispatchEvent(new Event('input'));
    page().querySelector<HTMLFormElement>('form.recherche')!.dispatchEvent(new Event('submit'));
    const requete = http.expectOne((r) => r.url === racine);
    expect(requete.request.params.get('recherche')).toBe('gestion');
    requete.flush([menu]);
    await stabiliser();
    expect(texte()).toContain('1 libellé.');

    void (ecran()['rechercher']() as Promise<void>);
    http.expectOne((r) => r.url === racine).flush('panne', { status: 503, statusText: 'Indisponible' });
    await stabiliser();
    expect(texte()).toContain('Aucun libellé ne correspond.');
  });

  it('renomme : ouvre le champ prérempli, enregistre, relit la liste et les libellés de la coquille', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    bouton('Modifier', 1).click();
    fixture.detectChanges();
    const champ = page().querySelector<HTMLInputElement>(`#libelle-navigation-administration-libelle-fr`)!;
    expect(champ.value).toBe('Administration');
    expect(texte()).toContain('Nouveau libellé (Français)');
    champ.value = 'Gestion';
    champ.dispatchEvent(new Event('input'));
    page().querySelector<HTMLFormElement>('form.edition')!.dispatchEvent(new Event('submit'));

    const envoi = http.expectOne(`${racine}/${MENU}/fr`);
    expect(envoi.request.method).toBe('PUT');
    expect(envoi.request.body).toEqual({ valeur: 'Gestion' });
    envoi.flush({});
    await stabiliser();
    await servirLaListe();
    http.expectOne(effectifs).flush({ [MENU]: 'Gestion' });
    await stabiliser();
    expect(succes).toHaveBeenCalledWith('Libellé enregistré', '« Gestion » s’affiche désormais (Français).');
    expect(page().querySelector('form.edition')).toBeNull();
  });

  it('annuler referme le champ; un refus le laisse ouvert, sans relire', async () => {
    bouton('Modifier').click();
    fixture.detectChanges();
    expect(page().querySelector<HTMLInputElement>('form.edition input')!.value).toBe('Management');
    bouton('Annuler').click();
    fixture.detectChanges();
    expect(page().querySelector('form.edition')).toBeNull();

    bouton('Modifier').click();
    fixture.detectChanges();
    const envoi = ecran()['enregistrer'](MENU as never, 'en' as never) as Promise<void>;
    http.expectOne(`${racine}/${MENU}/en`).flush({ detail: 'texte seul' }, { status: 422, statusText: 'Refus' });
    await envoi;
    fixture.detectChanges();
    expect(page().querySelector('form.edition')).not.toBeNull();
    http.expectNone((r) => r.url === racine);
  });

  it('revient au libellé livré et relit l’historique ouvert; un refus ne relit rien', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    bouton('Historique').click();
    http.expectOne(`${racine}/${MENU}/historique`).flush([
      { cle: MENU, langue: 'en', valeur: 'Management', auteur: 'admin', saisieA: '2026-11-24T17:00:00Z' },
    ]);
    await stabiliser();
    expect(texte()).toContain('Anglais : « Management » — admin');
    expect(bouton('Historique').getAttribute('aria-expanded')).toBe('true');

    bouton('Revenir au libellé livré').click();
    const retour = http.expectOne(`${racine}/${MENU}/en`);
    expect(retour.request.method).toBe('DELETE');
    retour.flush({});
    await stabiliser();
    await servirLaListe();
    http.expectOne(effectifs).flush({});
    await stabiliser();
    http.expectOne(`${racine}/${MENU}/historique`).flush([
      { cle: MENU, langue: 'en', valeur: null, auteur: 'admin', saisieA: '2026-11-24T18:00:00Z' },
      // Tel que l'API le sert (champs nuls omis) : sans « valeur », c'est aussi un retour au livré.
      { cle: MENU, langue: 'fr', auteur: 'admin', saisieA: '2026-11-24T17:30:00Z' },
      { cle: MENU, langue: 'en', valeur: 'Management', auteur: 'admin', saisieA: '2026-11-24T17:00:00Z' },
    ]);
    await stabiliser();
    expect(succes).toHaveBeenCalledWith('Libellé livré rétabli', `${MENU} (Anglais) affiche de nouveau le texte livré.`);
    expect(texte()).toContain('Anglais : retour au libellé livré — admin');
    expect(texte()).toContain('Français : retour au libellé livré — admin');
    expect(texte()).not.toContain('undefined');

    const refus = ecran()['retablir'](MENU as never, 'fr' as never) as Promise<void>;
    http.expectOne(`${racine}/${MENU}/fr`).flush({}, { status: 422, statusText: 'Refus' });
    await refus;
    http.expectNone((r) => r.url === racine);
  });

  it('l’historique se replie, dit quand rien n’a changé, et se tait en cas de panne', async () => {
    bouton('Historique', 1).click();
    http.expectOne(`${racine}/${BANDEAU}/historique`).flush('panne', { status: 503, statusText: 'Indisponible' });
    await stabiliser();
    expect(texte()).toContain('Ce libellé n’a jamais été modifié.');
    bouton('Historique', 1).click();
    await stabiliser();
    expect(texte()).not.toContain('Ce libellé n’a jamais été modifié.');
  });

  it('nomme une carte par sa clé si aucune traduction n’est livrée', () => {
    expect(ecran()['titre']({ cle: 'a.b', traductions: [] } as never)).toBe('a.b');
    expect(ecran()['titre']({ cle: 'a.b', traductions: [bandeau.traductions[1]] } as never)).toBe('{{environnement}}');
  });

  it('montre les libellés par tranches de cinquante', async () => {
    const recherche = page().querySelector<HTMLFormElement>('form')!;
    recherche.dispatchEvent(new Event('submit'));
    await servirLaListe(Array.from({ length: 70 }, (_, rang) => ({ ...menu, cle: `ecran.essai.texte-${rang}` })));
    expect(texte()).toContain('70 libellés.');
    expect(page().querySelectorAll('h2').length).toBe(50);
    bouton('Afficher plus de libellés').click();
    fixture.detectChanges();
    expect(page().querySelectorAll('h2').length).toBe(70);
    expect(bouton('Afficher plus de libellés')).toBeUndefined();
  });
});
