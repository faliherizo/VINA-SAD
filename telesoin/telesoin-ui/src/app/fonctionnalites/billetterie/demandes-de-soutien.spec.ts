import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { DemandesDeSoutien } from './demandes-de-soutien';
import { demandeDEssai } from './donnees-de-test';

const LISTE = urlApi('/api/soutien/demandes');

/** Demandes de soutien de l'établissement (Devis 14.1, 14.2; ADR-0105). */
describe('Demandes de soutien', () => {
  let fixture: ComponentFixture<DemandesDeSoutien>;
  let http: HttpTestingController;
  let page: HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  function texte(): string {
    return page.textContent?.replace(/\s+/g, ' ') ?? '';
  }

  function bouton(libelle: string): HTMLButtonElement {
    const trouve = Array.from(page.querySelectorAll('button')).find((b) => b.textContent?.includes(libelle));
    if (!trouve) {
      throw new Error(`Bouton « ${libelle} » absent`);
    }
    return trouve as HTMLButtonElement;
  }

  function saisir(selecteur: string, valeur: string): void {
    const champ = page.querySelector(selecteur) as HTMLInputElement | HTMLTextAreaElement | HTMLSelectElement;
    champ.value = valeur;
    champ.dispatchEvent(new Event(champ instanceof HTMLSelectElement ? 'change' : 'input'));
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [DemandesDeSoutien],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(DemandesDeSoutien);
    page = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('liste les demandes avec leur numéro, leur état, leur priorité et leurs échéances', async () => {
    http.expectOne(LISTE).flush([demandeDEssai(), demandeDEssai({ identifiant: 'd2', numero: 'SOU-2026-000124', priorite: 'P1', etat: 'PRIS_EN_CHARGE' })]);
    await stabiliser();

    expect(texte()).toContain('SOU-2026-000123');
    expect(texte()).toContain('Ouverte, en attente de prise en charge');
    expect(texte()).toContain('Priorité : Non qualifiée');
    expect(texte()).toContain('Priorité : P1');
    expect(texte()).toContain('en cours, dans le délai');
    expect(texte()).toContain('délai non fixé');
  });

  it('refuse une saisie incomplète, puis ouvre la demande et annonce son numéro', async () => {
    http.expectOne(LISTE).flush([]);
    await stabiliser();
    expect(texte()).toContain('Aucune demande de soutien.');

    (page.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await stabiliser();
    expect(page.querySelector('[role="alert"]')?.textContent).toContain('Indiquez l’objet');

    saisir('#demande-objet', 'Agenda vide');
    (page.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await stabiliser();
    expect(page.querySelector('[role="alert"]')?.textContent).toContain('Décrivez le problème');

    saisir('#demande-categorie', 'ANOMALIE');
    saisir('#demande-gravite', 'P2');
    saisir('#demande-description', 'Rien ne s’affiche.');
    (page.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    const ouverture = http.expectOne((r) => r.url === LISTE && r.method === 'POST');
    expect(ouverture.request.body).toEqual({
      categorie: 'ANOMALIE',
      graviteDeclaree: 'P2',
      objet: 'Agenda vide',
      description: 'Rien ne s’affiche.',
    });
    ouverture.flush(demandeDEssai());
    await stabiliser();
    http.expectOne((r) => r.url === LISTE && r.method === 'GET').flush([demandeDEssai()]);
    await stabiliser();

    expect(page.querySelector('[role="status"]')?.textContent).toContain('Demande SOU-2026-000123 ouverte');
    expect((page.querySelector('#demande-objet') as HTMLInputElement).value).toBe('');
  });

  it('un refus à l’ouverture garde la saisie', async () => {
    http.expectOne(LISTE).flush([]);
    await stabiliser();
    saisir('#demande-objet', 'Objet');
    saisir('#demande-description', 'Description');
    (page.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    http.expectOne((r) => r.method === 'POST').flush({ title: 'Accès refusé' }, { status: 403, statusText: 'Forbidden' });
    await stabiliser();
    expect((page.querySelector('#demande-objet') as HTMLInputElement).value).toBe('Objet');
  });

  it('suit une demande : historique, commentaire; une demande résolue se rouvre ou se ferme', async () => {
    http.expectOne(LISTE).flush([demandeDEssai()]);
    await stabiliser();

    bouton('Suivre').click();
    http.expectOne(urlApi('/api/soutien/demandes/d1')).flush(demandeDEssai({
      faits: [
        ...demandeDEssai().faits,
        { identifiant: 'f2', nature: 'QUALIFICATION', auteur: 'soutien.a', survenuA: '2026-11-24T14:05:00Z', texte: '', interne: false, priorite: 'P2' },
        { identifiant: 'f3', nature: 'COMMENTAIRE', auteur: 'soutien.a', survenuA: '2026-11-24T14:10:00Z', texte: 'Nous regardons.', interne: false },
      ],
    }));
    await stabiliser();
    expect(texte()).toContain('Priorité attribuée (P2)');
    expect(texte()).toContain('Nous regardons.');
    expect(bouton('Masquer le suivi').getAttribute('aria-expanded')).toBe('true');

    bouton('Ajouter le commentaire').click();
    await stabiliser();
    expect(page.querySelector('[role="alert"]')?.textContent).toContain('Écrivez le commentaire.');
    saisir('#commentaire-d1', 'Toujours vide.');
    bouton('Ajouter le commentaire').click();
    const commentaire = http.expectOne(urlApi('/api/soutien/demandes/d1/commentaires'));
    expect(commentaire.request.body).toEqual({ texte: 'Toujours vide.' });
    commentaire.flush(demandeDEssai({ etat: 'RESOLU' }));
    await stabiliser();
    expect(page.querySelector('[role="status"]')?.textContent).toContain('Commentaire ajouté.');

    bouton('Rouvrir la demande').click();
    await stabiliser();
    expect(page.querySelector('[role="alert"]')?.textContent).toContain('Indiquez pourquoi');
    saisir('#motif-d1', 'Le problème revient.');
    bouton('Rouvrir la demande').click();
    http.expectOne(urlApi('/api/soutien/demandes/d1/reouverture')).flush(demandeDEssai({ etat: 'RESOLU' }));
    await stabiliser();
    expect(page.querySelector('[role="status"]')?.textContent).toContain('rouverte');

    bouton('Fermer la demande').click();
    http.expectOne(urlApi('/api/soutien/demandes/d1/fermeture')).flush(demandeDEssai({ etat: 'FERME' }));
    await stabiliser();
    expect(texte()).toContain('Fermée');
    expect(texte()).not.toContain('Ajouter le commentaire');

    bouton('Masquer le suivi').click();
    await stabiliser();
    expect(texte()).not.toContain('Rouvrir la demande');
  });

  it('un refus pendant le suivi recharge la liste', async () => {
    http.expectOne(LISTE).flush([demandeDEssai({ etat: 'RESOLU' })]);
    await stabiliser();
    bouton('Suivre').click();
    http.expectOne(urlApi('/api/soutien/demandes/d1')).flush(demandeDEssai({ etat: 'RESOLU' }));
    await stabiliser();
    bouton('Fermer la demande').click();
    http.expectOne(urlApi('/api/soutien/demandes/d1/fermeture')).flush({ title: 'Règle' }, { status: 422, statusText: 'Unprocessable' });
    await stabiliser();
    http.expectOne(LISTE).flush([demandeDEssai({ etat: 'FERME' })]);
    await stabiliser();
    expect(texte()).toContain('Fermée');
    bouton('Masquer le suivi').click();
    await stabiliser();

    bouton('Suivre').click();
    http.expectOne(urlApi('/api/soutien/demandes/d1')).flush({}, { status: 404, statusText: 'Not Found' });
    await stabiliser();
    http.expectOne(LISTE).flush({}, { status: 500, statusText: 'Erreur' });
    await stabiliser();
    expect(texte()).toContain('Aucune demande de soutien.');
  });
});
