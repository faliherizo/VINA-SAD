import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../noyau/configuration';

/**
 * Réponse de l'aide automatisée.
 *
 * <p>Deux issues, et deux seulement : soit elle répond en citant ce sur quoi elle s'appuie, soit
 * elle oriente vers l'équipe en disant pourquoi. Le serveur refuse toute autre forme — notamment une
 * réponse sans source, qui serait tirée d'ailleurs que du dossier de la personne.
 */
export interface ReponseAssistant {
  readonly texte: string;
  readonly sources: readonly string[];
  readonly orienteVersLEquipe: boolean;
  readonly motifDOrientation: string | null;
  /** Déjà rédigé : la personne n'a pas à réécrire sa question pour l'équipe. */
  readonly messageProposeALEquipe: string | null;
  readonly signature: string;
}

/**
 * Assistant conversationnel du domicile (section 10.6 de l'avis).
 *
 * <p>Aucune conversation n'est conservée, ni ici ni sur le serveur : chaque question est
 * indépendante. Un fil gardé deviendrait un second dossier, hors du dossier, que personne ne
 * relirait et que rien n'obligerait à respecter les règles du premier. Ce qui mérite d'être gardé
 * part à l'équipe par la messagerie, où c'est daté, imputé et lu.
 */
@Injectable({ providedIn: 'root' })
export class ServiceAssistant {
  private readonly http = inject(HttpClient);

  private readonly reponseCourante = signal<ReponseAssistant | null>(null);
  private readonly interrogationEnCours = signal(false);
  private readonly echecCourant = signal<string | null>(null);

  readonly reponse = this.reponseCourante.asReadonly();
  readonly enCours = this.interrogationEnCours.asReadonly();
  readonly echec = this.echecCourant.asReadonly();

  async poser(identifiantUsager: string, question: string): Promise<void> {
    this.interrogationEnCours.set(true);
    this.echecCourant.set(null);
    this.reponseCourante.set(null);
    try {
      this.reponseCourante.set(
        await firstValueFrom(
          this.http.post<ReponseAssistant>(
            urlApi(`/api/assistant/usagers/${encodeURIComponent(identifiantUsager)}/questions`),
            { question: question.trim() },
          ),
        ),
      );
    } catch (erreur) {
      /*
       * L'assistant qui ne répond pas ne doit pas laisser la personne sans issue.
       *
       * Le message dit quoi faire, et la messagerie reste juste en dessous. Un simple « erreur »
       * la laisserait recommencer indéfiniment devant un écran qui ne bouge pas.
       *
       * Un refus n'est pas une panne. Le serveur oppose un 403 tant que l'aide automatisée n'a pas
       * été consentie sur ce dossier — une décision que l'usagère prend elle-même, plus bas dans
       * cette même page. Annoncer une panne lui cachait la seule chose qu'elle pouvait faire.
       */
      const refusee = erreur instanceof HttpErrorResponse && erreur.status === 403;
      this.echecCourant.set(
        refusee
          ? "L'aide automatisée n'est pas autorisée sur votre dossier. Vous pouvez l'autoriser "
            + 'juste au-dessus, dans « Mon choix sur l’aide automatisée », ou écrire directement à '
            + 'votre équipe ci-dessous.'
          : "L'aide automatisée ne répond pas en ce moment. Votre équipe, elle, reste joignable : "
            + 'écrivez-lui ci-dessous.',
      );
    } finally {
      this.interrogationEnCours.set(false);
    }
  }

  /**
   * Transmet à l'équipe le message que l'assistant a rédigé.
   *
   * <p>Posté ici plutôt que par le service du fil, et ce n'est pas un contournement : celui-ci est
   * fourni <em>par instance</em> de composant d'échanges, chacun possédant son propre état. Un
   * voisin ne peut donc pas s'en servir — et n'en a pas besoin : le message part par la même
   * adresse, le serveur le diffuse en temps réel, et le fil se recharge de lui-même en l'entendant
   * arriver.
   */
  async transmettreALEquipe(identifiantUsager: string, message: string): Promise<boolean> {
    try {
      await firstValueFrom(
        this.http.post(
          urlApi(`/api/communication/usagers/${encodeURIComponent(identifiantUsager)}/messages`),
          { contenu: message.trim() },
        ),
      );
      return true;
    } catch {
      this.echecCourant.set(
        "Le message n'est pas parti. Réessayez, ou écrivez directement à votre équipe ci-dessous.",
      );
      return false;
    }
  }

  oublier(): void {
    this.reponseCourante.set(null);
    this.echecCourant.set(null);
  }
}
