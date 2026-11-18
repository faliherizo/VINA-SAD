package ca.vinaitsolution.telesoin.application.suivi;

import ca.vinaitsolution.telesoin.application.organisation.PorteeDesEquipes;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import java.time.Clock;
import java.util.List;
import java.util.Optional;

/**
 * Portée d'équipe sur le dossier d'un usager (FONC-T01, ADR-0007) : santé, chronologie, notes
 * d'intervention, messagerie, rappels, appels, éducation, aide à l'interprétation — et les actes de
 * soin, chacun décidé par sa permission (écrire, participer à un appel, saisir pour autrui, demander
 * une synthèse).
 *
 * <p>Un usager relève de l'équipe responsable de son épisode de suivi ouvert — celle que vérifient
 * déjà le dossier de télésuivi et ses alertes. Sans épisode ouvert, ou sans équipe responsable, il
 * relève de tout l'établissement : il reste fermé à qui ne tient sa permission que d'un rôle
 * d'équipe.
 *
 * <p>L'épisode n'est lu que si la permission est limitée à l'équipe : les rôles de départ, qui
 * s'exercent sur l'établissement entier, ne paient aucune lecture de plus.
 */
public class PorteeDuDossier implements PorteeDAccesAuDossier {

    private final PorteeDesEquipes equipes;
    private final DepotEpisodesSuivi episodes;
    private final DepotConsentements consentements;
    private final Clock horloge;

    public PorteeDuDossier(PorteeDesEquipes equipes, DepotEpisodesSuivi episodes,
                           DepotConsentements consentements, Clock horloge) {
        this.equipes = equipes;
        this.episodes = episodes;
        this.consentements = consentements;
        this.horloge = horloge;
    }

    /**
     * Titre d'accès au dossier ({@link AccesAuDossier}), ouvert en plus au rôle d'équipe sur les
     * usagers de ses équipes.
     *
     * <p>Le titre de l'usager lui-même et celui du proche consenti ne changent pas : la règle du
     * domaine les juge comme avant. Elle refuse en revanche le titre professionnel tenu d'un rôle
     * d'équipe, faute de connaître l'équipe; c'est ici, où elle se lit, qu'il s'accorde — et que son
     * refus dit pourquoi.
     */
    @Override
    public void exigerLAcces(ContexteAutorisation contexte, IdentifiantUsager usager,
                             AccesAuDossier.Action action) {
        List<Consentement> dontBeneficie = consentements.dontBeneficie(contexte.identifiantUtilisateur());
        if (!contexte.estLimiteeALEquipe(action.permission())) {
            AccesAuDossier.exiger(contexte, usager, action, dontBeneficie, horloge.instant());
        } else if (!AccesAuDossier.admet(contexte, usager, action, dontBeneficie, horloge.instant())) {
            exiger(contexte, action.permission(), usager);
        }
    }

    /**
     * Refuse une lecture ou une écriture décidée par cette permission sur un usager qu'aucune des
     * équipes actives de la personne ne suit — si la permission est limitée à l'équipe.
     */
    @Override
    public void exiger(ContexteAutorisation contexte, String permission, IdentifiantUsager usager) {
        if (contexte.estLimiteeALEquipe(permission)) {
            equipes.exiger(contexte, permission, equipeResponsable(contexte, usager));
        }
    }

    /** Portée de lecture de cette permission, à traduire en clause de requête par le dépôt. */
    public PorteeDeLecture de(ContexteAutorisation contexte, String permission) {
        return equipes.de(contexte, permission);
    }

    private Optional<IdentifiantEquipe> equipeResponsable(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return episodes.episodeOuvertDe(contexte, usager).flatMap(EpisodeSuivi::equipeResponsable);
    }
}
