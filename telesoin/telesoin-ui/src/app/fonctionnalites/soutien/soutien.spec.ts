import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { AccesDeSoutien } from './service-soutien';
import { Soutien } from './soutien';

/** Écran de l'établissement : décider des accès de soutien et voir les actes (critère 16.7, ADR-0037). */
describe('Accès de soutien (établissement)', () => {
  let fixture: ComponentFixture<Soutien>;
  let serveur: HttpTestingController;
  let notifications: Notifications;
  let permis: boolean;
  let ecran: {
    saisie: { heures: number | null | string; motif: string };
    ouvert: { (): string | null };
    erreur: { (): string | null };
    actesDe: { (): string | null };
    ouvrir(acces: AccesDeSoutien, geste: string): void;
    fermer(): void;
    approuver(acces: AccesDeSoutien): Promise<void>;
    motiver(acces: AccesDeSoutien): Promise<void>;
    voirLesActes(acces: AccesDeSoutien): Promise<void>;
    natureEnClair(nature: string): string;
  };

  const liste = urlApi('/api/administration/soutien/acces');
  const enAttente: AccesDeSoutien = {
    identifiant: 'a1', etablissement: 'SQ-CN', demandeur: 'soutien.a', motif: 'Diagnostic des envois',
    referenceDuBillet: 'BIL-7', portees: [{ code: 'CONFIGURATION', libelle: 'Paramètres en vigueur' }], heuresDemandees: 4,
    demandeLe: '2026-11-19T14:00:00Z', situation: 'EN_ATTENTE', situationEnClair: 'En attente', debut: null, fin: null,
    echeanceLocale: null, fuseau: 'America/Toronto', decisions: [],
  };
  const enCours: AccesDeSoutien = {
    ...enAttente, identifiant: 'a2', situation: 'EN_COURS', situationEnClair: 'En cours', debut: '2026-11-19T15:00:00Z',
    fin: '2026-11-19T19:00:00Z', echeanceLocale: '2026-11-19T14:00:00',
    decisions: [{ nature: 'APPROBATION', par: 'admin.b', motif: null, le: '2026-11-19T15:00:00Z' }],
  };
  const refuse: AccesDeSoutien = {
    ...enAttente, identifiant: 'a3', situation: 'REFUSE', situationEnClair: 'Refusé',
    decisions: [{ nature: 'REFUS', par: 'admin.b', motif: 'Pas de billet', le: '2026-11-19T15:00:00Z' }],
  };

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  async function creer(lu: unknown = [enAttente, enCours, refuse], panne = false): Promise<void> {
    TestBed.configureTestingModule({ imports: [Soutien], providers: [provideHttpClient(), provideHttpClientTesting()] });
    serveur = TestBed.inject(HttpTestingController);
    notifications = TestBed.inject(Notifications);
    spyOn(notifications, 'succes');
    spyOn(TestBed.inject(ContexteUtilisateur), 'possedeLaPermission').and.callFake(() => permis);
    fixture = TestBed.createComponent(Soutien);
    ecran = fixture.componentInstance as never;
    fixture.detectChanges();
    const requete = serveur.expectOne(liste);
    if (panne) {
      requete.error(new ProgressEvent('panne'));
    } else {
      requete.flush(lu as object);
    }
    await stabiliser();
  }

  async function relire(): Promise<void> {
    await stabiliser();
    serveur.expectOne(liste).flush([enAttente, enCours, refuse]);
    await stabiliser();
  }

  beforeEach(() => {
    permis = true;
  });

  afterEach(() => serveur.verify());

  it('montre chaque demande, sa portée, son échéance à l’heure de l’établissement et ses décisions', async () => {
    await creer();
    expect(texte()).toContain('En attente — demandé par soutien.a');
    expect(texte()).toContain('Motif : Diagnostic des envois · billet BIL-7');
    expect(texte()).toContain('Peut lire : Paramètres en vigueur');
    expect(texte()).toContain('heure de l’établissement, America/Toronto');
    expect(texte()).toContain('Approuvé par admin.b');
    expect(texte()).toContain('Refusé par admin.b');
    expect(texte()).toContain('motif : Pas de billet');
    expect(ecran.natureEnClair('REVOCATION')).toBe('Révoqué');
    expect(ecran.natureEnClair('AUTRE')).toBe('AUTRE');
    const boutons = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('button')).map((b) => b.textContent?.trim());
    expect(boutons).toContain('Approuver');
    expect(boutons).toContain('Révoquer');
  });

  it('sans la permission de décider, n’offre que la lecture des actes', async () => {
    permis = false;
    await creer();
    const boutons = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('button')).map((b) => b.textContent?.trim());
    expect(boutons).not.toContain('Approuver');
    expect(boutons).toContain('Voir les actes');
  });

  it('dit quand il n’y a rien, ou quand la lecture échoue', async () => {
    await creer([], true);
    expect(texte()).toContain('Aucune demande d’accès de soutien');
  });

  it('approuve pour la durée demandée ou moins, et refuse une durée hors bornes', async () => {
    await creer();
    ecran.ouvrir(enAttente, 'APPROUVER');
    fixture.detectChanges();
    expect(texte()).toContain('Durée accordée (heures)');
    ecran.saisie.heures = 9;
    await ecran.approuver(enAttente);
    expect(ecran.erreur()).toContain('de 1 à 4 heures');

    ecran.saisie.heures = 2;
    const approbation = ecran.approuver(enAttente);
    const requete = serveur.expectOne(`${liste}/a1/approbation`);
    expect(requete.request.body).toEqual({ heures: 2 });
    requete.flush(enCours);
    await relire();
    await approbation;
    expect(notifications.succes).toHaveBeenCalledWith('Accès approuvé : il court jusqu’à son échéance.');
    expect(ecran.ouvert()).toBeNull();

    ecran.ouvrir(enAttente, 'APPROUVER');
    ecran.saisie.heures = '';
    const sansDuree = ecran.approuver(enAttente);
    const vide = serveur.expectOne(`${liste}/a1/approbation`);
    expect(vide.request.body).toEqual({ heures: null });
    vide.flush({ message: 'déjà décidée' }, { status: 422, statusText: 'Unprocessable' });
    await sansDuree;
    expect(ecran.ouvert()).not.toBeNull();
    ecran.fermer();
    expect(ecran.ouvert()).toBeNull();
  });

  it('refuse et révoque avec un motif, exigé avant tout envoi', async () => {
    await creer();
    ecran.ouvrir(enAttente, 'REFUSER');
    fixture.detectChanges();
    expect(texte()).toContain('Motif du refus');
    await ecran.motiver(enAttente);
    expect(ecran.erreur()).toBe('Indiquez le motif du refus.');
    ecran.saisie.motif = ' Pas de billet ';
    const refus = ecran.motiver(enAttente);
    const requete = serveur.expectOne(`${liste}/a1/refus`);
    expect(requete.request.body).toEqual({ motif: 'Pas de billet' });
    requete.flush(refuse);
    await relire();
    await refus;
    expect(notifications.succes).toHaveBeenCalledWith('Demande refusée : rien n’est ouvert.');

    ecran.ouvrir(enCours, 'REVOQUER');
    fixture.detectChanges();
    expect(texte()).toContain('Motif de la révocation');
    await ecran.motiver(enCours);
    expect(ecran.erreur()).toBe('Indiquez le motif de la révocation.');
    ecran.saisie.motif = 'Intervention close';
    const revocation = ecran.motiver(enCours);
    serveur.expectOne(`${liste}/a2/revocation`).flush(enCours);
    await relire();
    await revocation;
    expect(notifications.succes).toHaveBeenCalledWith('Accès révoqué : la lecture suivante du soutien sera refusée.');

    ecran.ouvrir(enCours, 'REVOQUER');
    ecran.ouvrir(enCours, 'REVOQUER');
    expect(ecran.ouvert()).toBeNull();
  });

  it('montre les actes faits sous un accès, et les replie', async () => {
    await creer();
    const lecture = ecran.voirLesActes(enCours);
    serveur.expectOne(`${liste}/a2/actes`).flush([
      { identifiant: 'x1', portee: 'CONFIGURATION', libelle: 'Paramètres en vigueur', auteur: 'soutien.a', survenuLe: '2026-11-19T15:30:00Z' },
    ]);
    await lecture;
    fixture.detectChanges();
    expect(texte()).toContain('Actes faits sous cet accès');
    expect(texte()).toContain('Paramètres en vigueur — soutien.a');
    await ecran.voirLesActes(enCours);
    expect(ecran.actesDe()).toBeNull();

    const vide = ecran.voirLesActes(enAttente);
    serveur.expectOne(`${liste}/a1/actes`).flush([]);
    await vide;
    fixture.detectChanges();
    expect(texte()).toContain('Aucune lecture faite sous cet accès.');

    const panne = ecran.voirLesActes(refuse);
    serveur.expectOne(`${liste}/a3/actes`).error(new ProgressEvent('panne'));
    await panne;
    expect(ecran.actesDe()).toBe('a1');
  });
});
