import { Component, computed, input, output, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Subject } from 'rxjs';

import { ContexteUtilisateur, Role } from '../noyau/contexte-utilisateur';
import { DateRegionale } from '../noyau/formats-regionaux';
import { ModulesOfferts } from '../noyau/modules-offerts';
import { Notifications } from '../noyau/notifications';
import { Echanges } from './echanges';
import { RefusTempsReel, EtatTempsReel, ServiceTempsReel } from './service-temps-reel';
import { ServiceCommunication, VueMessage, VueRappel } from './service-communication';

/** Doublures des blocs d'appel et du chargeur : ils ont leurs propres essais; ici, seul compte ce qu'on leur passe. */
@Component({ selector: 'ts-appel', template: '<p class="appel">{{ identifiantUsager() }} {{ parLEquipe() }} {{ peutAppeler() }}</p>' })
class AppelDouble {
  readonly identifiantUsager = input.required<string>();
  readonly parLEquipe = input(true);
  readonly peutAppeler = input(true);
  readonly ecrire = output<string>();
}
@Component({ selector: 'ts-appel-entrant', template: '<p class="entrant">{{ vueProfessionnelle() }}</p>' })
class AppelEntrantDouble {
  readonly identifiantUsager = input.required<string>();
  readonly vueProfessionnelle = input(false);
}
@Component({ selector: 'ts-chargeur-progressif', template: '<button type="button" class="suite" (click)="chargerLaSuite.emit()">{{ charges() }}/{{ total() }}</button>' })
class ChargeurDouble {
  readonly charges = input.required<number>();
  readonly total = input.required<number>();
  readonly libelle = input<string>();
  readonly resteACharger = input.required<boolean>();
  readonly enChargement = input(false);
  readonly chargerLaSuite = output<void>();
}

class ServiceCommunicationDouble {
  readonly rappels = signal<readonly VueRappel[]>([]);
  readonly messages = signal<readonly VueMessage[]>([]);
  readonly enChargement = signal(false);
  readonly enEnvoi = signal(false);
  readonly total = signal(0);
  readonly nombreCharges = computed(() => this.messages().length);
  readonly resteACharger = signal(false);
  readonly nonLus = computed(() => this.messages().filter((message) => !message.lu).length);
  readonly rappelsEnRetard = computed(() => this.rappels().filter((rappel) => rappel.enRetard).length);
  readonly ouvrir = jasmine.createSpy('ouvrir').and.resolveTo();
  readonly chargerLaSuite = jasmine.createSpy('chargerLaSuite').and.resolveTo();
  readonly envoyer = jasmine.createSpy('envoyer').and.resolveTo(true);
  readonly marquerLu = jasmine.createSpy('marquerLu').and.resolveTo();
  readonly marquerCommeLus = jasmine.createSpy('marquerCommeLus').and.resolveTo();
}

class TempsReelDouble {
  readonly etat = signal<EtatTempsReel>('ouvert');
  readonly messagesRecus = new Subject<unknown>();
  readonly refusRecus = new Subject<RefusTempsReel>();
  readonly messages = this.messagesRecus.asObservable();
  readonly refus = this.refusRecus.asObservable();
  readonly ouvrir = jasmine.createSpy('ouvrir');
}

const MESSAGES: VueMessage[] = [
  { identifiant: 'm1', auteur: 'inf.tremblay', nomAuteur: 'Marie Tremblay', roleAuteur: 'INTERVENANT', libelleRoleAuteur: 'Équipe', contenu: 'Bonjour', envoyeA: '2026-11-30T10:00:00Z', lu: true },
  { identifiant: 'm2', auteur: 'u1', roleAuteur: 'USAGER', libelleRoleAuteur: 'Usager', contenu: 'Merci', envoyeA: '2026-11-30T11:00:00Z', lu: false },
];

/** Rappels, appel et messagerie d'un usager (sections 10.4 et 10.6 de l'avis), du dossier comme de l'espace de l'usager. */
describe('Échanges', () => {
  let service: ServiceCommunicationDouble;
  let tempsReel: TempsReelDouble;
  let offre: boolean | null;
  let notifications: jasmine.SpyObj<Notifications>;

  beforeEach(() => {
    service = new ServiceCommunicationDouble();
    tempsReel = new TempsReelDouble();
    offre = true;
    notifications = jasmine.createSpyObj<Notifications>('Notifications', ['erreur']);
    TestBed.configureTestingModule({
      providers: [
        { provide: ServiceTempsReel, useValue: tempsReel },
        { provide: ModulesOfferts, useValue: { aMontrer: () => offre } },
        { provide: Notifications, useValue: notifications },
      ],
    });
    TestBed.overrideComponent(Echanges, {
      set: {
        imports: [AppelDouble, AppelEntrantDouble, ChargeurDouble, DateRegionale],
        providers: [{ provide: ServiceCommunication, useValue: service }],
      },
    });
  });

  function connecter(roles: Role[], permissions?: string[]): void {
    TestBed.inject(ContexteUtilisateur).definir({
      identifiant: 'p1', nomAffichage: 'Personne', etablissement: 'E1', nomEtablissement: 'Établissement', roles, permissions,
    });
  }

  function monter(entrees: Record<string, unknown> = {}): ComponentFixture<Echanges> {
    const fixture = TestBed.createComponent(Echanges);
    fixture.componentRef.setInput('identifiantUsager', 'u1');
    for (const [nom, valeur] of Object.entries(entrees)) {
      fixture.componentRef.setInput(nom, valeur);
    }
    fixture.detectChanges();
    return fixture;
  }

  function page(fixture: ComponentFixture<Echanges>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function messagerie(fixture: ComponentFixture<Echanges>): HTMLElement | null {
    return page(fixture).querySelector('section[aria-label="Messagerie"]');
  }

  it('ouvre le fil et le direct de l’usager une seule fois; l’appel reçoit le droit d’appeler', () => {
    connecter(['ROLE_TS_INTERVENANT']);
    const fixture = monter({ vueProfessionnelle: true });
    expect(service.ouvrir).toHaveBeenCalledOnceWith('u1');
    expect(tempsReel.ouvrir).toHaveBeenCalledOnceWith('u1');
    expect(page(fixture).querySelector('.appel')?.textContent).toBe('u1 true true');
    expect(page(fixture).querySelector('.entrant')?.textContent).toBe('true');
    fixture.componentRef.setInput('avecRappels', false);
    fixture.detectChanges();
    expect(service.ouvrir).toHaveBeenCalledTimes(1);

    fixture.componentRef.setInput('identifiantUsager', 'u2');
    fixture.detectChanges();
    expect(service.ouvrir).toHaveBeenCalledWith('u2');
    expect(tempsReel.ouvrir).toHaveBeenCalledWith('u2');

    // Un identifiant vide ne charge rien.
    fixture.componentRef.setInput('identifiantUsager', '');
    fixture.detectChanges();
    expect(service.ouvrir).toHaveBeenCalledTimes(2);
  });

  it('rappels : vides, ou listés avec l’échéance et le compte des retards', () => {
    connecter(['ROLE_TS_INTERVENANT']);
    let fixture = monter();
    expect(page(fixture).textContent).toContain('Aucune mesure attendue dans les prochaines heures.');
    expect(page(fixture).querySelector('.ts-badge--vigilance')).toBeNull();
    fixture.destroy();

    service.rappels.set([
      { occurrence: 'o1', parametre: 'pouls', libelle: 'Pouls', echeance: '2026-11-30T08:00:00Z', enRetard: true, message: 'Prenez votre pouls' },
      { occurrence: 'o2', parametre: 'poids', libelle: 'Poids', echeance: '2026-12-01T08:00:00Z', enRetard: false, message: 'Pesez-vous' },
    ]);
    fixture = monter();
    expect(page(fixture).querySelector('.ts-badge--vigilance')?.textContent?.trim()).toBe('1 en retard');
    const rappels = [...page(fixture).querySelectorAll('li.rappel')];
    expect(rappels[0].classList).toContain('rappel--retard');
    expect(rappels[0].querySelector('.rappel__echeance')?.textContent).toContain('Attendue le');
    expect(rappels[1].querySelector('.rappel__echeance')?.textContent).toContain('Prévue le');
  });

  it('dans l’espace de l’usager, ni rappels ni écriture interdite : il écrit à son propre titre', () => {
    connecter(['ROLE_TS_USAGER']);
    const fixture = monter({ avecRappels: false });
    expect(page(fixture).querySelector('section[aria-label="Rappels de prise de mesure"]')).toBeNull();
    expect(page(fixture).querySelector('.appel')?.textContent).toBe('u1 false true');
    expect(messagerie(fixture)?.querySelector('textarea')).not.toBeNull();
  });

  it('messagerie retirée à l’établissement : l’usager n’a plus le bloc ni le fil, l’appel demeure', () => {
    connecter(['ROLE_TS_PROCHE']);
    offre = false;
    const fixture = monter({ avecRappels: false });
    expect(messagerie(fixture)).toBeNull();
    expect(service.ouvrir).not.toHaveBeenCalled();
    expect(tempsReel.ouvrir).toHaveBeenCalledWith('u1');
    expect(page(fixture).querySelector('.appel')).not.toBeNull();
    tempsReel.messagesRecus.next({});
    expect(service.ouvrir).not.toHaveBeenCalled();
  });

  it('offre encore inconnue : rien n’est ouvert tant qu’elle ne l’est pas', () => {
    connecter(['ROLE_TS_USAGER']);
    offre = null;
    const fixture = monter({ avecRappels: false });
    expect(messagerie(fixture)).toBeNull();
    expect(service.ouvrir).not.toHaveBeenCalled();
    expect(tempsReel.ouvrir).not.toHaveBeenCalled();
  });

  it('fil : vide, en chargement, ou listé avec non-lus et « Marquer comme lu »; la suite se charge', async () => {
    connecter(['ROLE_TS_INTERVENANT']);
    service.enChargement.set(true);
    const fixture = monter();
    expect(messagerie(fixture)?.querySelector('.squelette-fil')).not.toBeNull();
    service.enChargement.set(false);
    fixture.detectChanges();
    expect(messagerie(fixture)?.textContent).toContain('Aucun message pour l\'instant.');

    service.messages.set(MESSAGES);
    service.total.set(5);
    fixture.detectChanges();
    expect(messagerie(fixture)?.querySelector('.ts-badge--information')?.textContent).toBe('1 non lu(s)');
    const fil = [...messagerie(fixture)!.querySelectorAll('li.message')];
    expect(fil.map((li) => li.getAttribute('data-role'))).toEqual(['INTERVENANT', 'USAGER']);
    // L'auteur se lit par son nom; sans nom connu (serveur antérieur), l'identifiant en tient lieu.
    expect(fil.map((li) => li.querySelector('.message__auteur')?.textContent)).toEqual(['Marie Tremblay', 'u1']);
    expect(fil[0].querySelector('button')).toBeNull();
    fil[1].querySelector('button')!.click();
    await fixture.whenStable();
    expect(service.marquerLu).toHaveBeenCalledWith('m2');

    const suite = messagerie(fixture)!.querySelector<HTMLButtonElement>('button.suite')!;
    expect(suite.textContent).toBe('2/5');
    suite.click();
    expect(service.chargerLaSuite).toHaveBeenCalled();
  });

  it('son propre message non encore lu par l’autre ne se marque pas lu : la lecture appartient au destinataire', () => {
    connecter(['ROLE_TS_INTERVENANT']);
    const fixture = monter();
    service.messages.set([
      { identifiant: 'm3', auteur: 'p1', nomAuteur: 'Personne', roleAuteur: 'INTERVENANT', libelleRoleAuteur: 'Équipe', contenu: 'Je vous rappelle', envoyeA: '2026-11-30T12:00:00Z', lu: false },
    ]);
    fixture.detectChanges();

    expect(messagerie(fixture)!.querySelector('li.message button')).toBeNull();
  });

  it('liaison instantanée dégradée ou retirée : c’est dit, une seule fois annoncé', () => {
    connecter(['ROLE_TS_INTERVENANT']);
    tempsReel.etat.set('degrade');
    const fixture = monter();
    expect(messagerie(fixture)?.querySelector('.precision--degrade[role="status"]')?.textContent).toContain('votre réseau la bloque');
    tempsReel.etat.set('retire');
    fixture.detectChanges();
    const rappel = messagerie(fixture)?.querySelector('.precision--degrade');
    expect(rappel?.textContent).toContain('votre accès a changé');
    expect(rappel?.getAttribute('role')).toBeNull();
  });

  it('un message reçu en direct relit le fil; un refus revient à son auteur seulement', () => {
    connecter(['ROLE_TS_INTERVENANT']);
    monter();
    service.ouvrir.calls.reset();
    tempsReel.messagesRecus.next({});
    expect(service.ouvrir).toHaveBeenCalledWith('u1');
    tempsReel.refusRecus.next({ refus: true, motif: 'Consentement retiré' });
    expect(notifications.erreur).toHaveBeenCalledWith('Message non transmis', 'Consentement retiré');
  });

  it('envoie le message rédigé; la zone se vide seulement si l’envoi réussit; bouton attendu pendant l’envoi', async () => {
    connecter(['ROLE_TS_INTERVENANT']);
    const fixture = monter();
    const zone = messagerie(fixture)!.querySelector<HTMLTextAreaElement>('textarea')!;
    expect(zone.getAttribute('aria-describedby')).toBe('aide-redaction-u1');
    const envoyer = [...messagerie(fixture)!.querySelectorAll<HTMLButtonElement>('button')]
      .find((b) => b.textContent?.trim() === 'Envoyer le message')!;

    zone.value = 'Rendez-vous demain';
    service.envoyer.and.resolveTo(false);
    envoyer.click();
    await fixture.whenStable();
    expect(service.envoyer).toHaveBeenCalledWith('Rendez-vous demain');
    expect(zone.value).toBe('Rendez-vous demain');

    service.envoyer.and.resolveTo(true);
    envoyer.click();
    await fixture.whenStable();
    expect(zone.value).toBe('');

    service.enEnvoi.set(true);
    fixture.detectChanges();
    expect(envoyer.disabled).toBeTrue();
  });

  it('un message reçu affiché est lu de lui-même; pas son propre message, ni par qui ne fait que parcourir', () => {
    connecter(['ROLE_TS_INTERVENANT']);
    const fixture = monter();
    service.messages.set([{ ...MESSAGES[1], auteur: 'p1' }]);
    fixture.detectChanges();
    expect(service.marquerCommeLus).withContext('son propre message n’est pas « non lu » pour soi').not.toHaveBeenCalled();

    service.messages.set(MESSAGES);
    fixture.detectChanges();
    expect(service.marquerCommeLus).toHaveBeenCalledOnceWith('p1');
  });

  it('le pilote clinique qui parcourt le fil ne l’efface pas pour l’équipe', () => {
    connecter(['ROLE_TS_PILOTAGE']);
    service.messages.set(MESSAGES);
    monter();
    expect(service.marquerCommeLus).not.toHaveBeenCalled();
  });

  it('un pilote clinique lit sans écrire : la raison est dite, aucun champ offert, et l’appel lui est refusé', () => {
    connecter(['ROLE_TS_PILOTAGE']);
    const fixture = monter();
    expect(messagerie(fixture)?.querySelector('textarea')).toBeNull();
    expect(messagerie(fixture)?.querySelector('[role="note"]')?.textContent).toContain('non d\'y écrire');
    expect(page(fixture).querySelector('.appel')?.textContent).toBe('u1 true false');
  });

  it('« écrire » depuis l’appel conduit à la zone de rédaction; sans zone, rien ne se passe', () => {
    connecter(['ROLE_TS_INTERVENANT']);
    let fixture = monter();
    const zone = messagerie(fixture)!.querySelector<HTMLTextAreaElement>('textarea')!;
    const defiler = spyOn(zone, 'scrollIntoView');
    const appel = fixture.debugElement.query((element) => element.componentInstance instanceof AppelDouble);
    (appel.componentInstance as AppelDouble).ecrire.emit('u1');
    expect(defiler).toHaveBeenCalledWith({ behavior: 'smooth', block: 'center' });
    expect(document.activeElement).toBe(zone);
    fixture.destroy();

    connecter(['ROLE_TS_PILOTAGE']);
    fixture = monter();
    const autre = fixture.debugElement.query((element) => element.componentInstance instanceof AppelDouble);
    expect(() => (autre.componentInstance as AppelDouble).ecrire.emit('u1')).not.toThrow();
  });
});
