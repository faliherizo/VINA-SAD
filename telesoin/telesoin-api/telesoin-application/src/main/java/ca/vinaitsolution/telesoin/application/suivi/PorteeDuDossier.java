package ca.vinaitsolution.telesoin.application.suivi;

import ca.vinaitsolution.telesoin.application.organisation.PorteeDesEquipes;
import ca.vinaitsolution.telesoin.application.usager.BorneTerritorialeDuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.InscriptionsDesUsagers;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.UsagerInscrit;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.Set;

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
 *
 * <p><strong>Écriture</strong> (C-2026-006, ADR-0155). La portée d'équipe ne dit rien de l'établissement :
 * un compte de B, tenant ses permissions d'un rôle de départ, passait la portée sur l'identifiant d'un
 * usager de A, et l'écriture créait une ligne de B rattachée à cet usager. Toute écriture exige donc en
 * plus la preuve {@link UsagerInscrit} : {@link #exigerLEcriture} la rend, et {@link #exigerLAcces} la
 * demande pour chaque acte qui n'est pas une lecture déclarée.
 *
 * <p><strong>Territoire</strong> (QR-06, US-600, ADR-0197). Quand l'établissement le règle ainsi, la
 * portée d'équipe se double d'une borne territoriale : la personne ne lit ni n'alimente plus que le
 * dossier des usagers qui résident dans ses territoires. La borne ne touche ni l'usager lui-même, ni
 * le proche consenti, ni les rôles qui s'exercent sur tout l'établissement.
 */
public class PorteeDuDossier implements PorteeDAccesAuDossier {

    /*
     * Les actes déclarés lecture; tout autre est une écriture et exige l'inscription. Un acte ajouté
     * à l'énumération sans être déclaré ici est donc écriture : refus par défaut.
     */
    private static final Set<AccesAuDossier.Action> LECTURES =
            Set.of(AccesAuDossier.Action.CONSULTER, AccesAuDossier.Action.LIRE_UNE_SYNTHESE);

    private final PorteeDesEquipes equipes;
    private final Registres registres;
    private final BorneTerritorialeDuDossier territoires;
    private final Clock horloge;

    /**
     * Ce que la portée lit : l'épisode (l'équipe responsable), les consentements (le titre du proche)
     * et les inscriptions (l'établissement de l'usager).
     */
    public record Registres(DepotEpisodesSuivi episodes, DepotConsentements consentements,
                            InscriptionsDesUsagers inscriptions) {
    }

    public PorteeDuDossier(PorteeDesEquipes equipes, Registres registres, BorneTerritorialeDuDossier territoires,
                           Clock horloge) {
        this.equipes = equipes;
        this.registres = registres;
        this.territoires = territoires;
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
        List<Consentement> dontBeneficie = registres.consentements().dontBeneficie(contexte.identifiantUtilisateur());
        if (!contexte.estLimiteeALEquipe(action.permission())) {
            AccesAuDossier.exiger(contexte, usager, action, dontBeneficie, horloge.instant());
        } else if (!AccesAuDossier.admet(contexte, usager, action, dontBeneficie, horloge.instant())) {
            exiger(contexte, action.permission(), usager);
        }
        if (!LECTURES.contains(action)) {
            UsagerInscrit.exiger(contexte, usager, registres.inscriptions());
        }
    }

    /**
     * Refuse une lecture ou une écriture décidée par cette permission sur un usager qu'aucune des
     * équipes actives de la personne ne suit — si la permission est limitée à l'équipe —, puis, si
     * l'établissement l'a réglé, sur un usager qui réside hors de ses territoires.
     */
    @Override
    public void exiger(ContexteAutorisation contexte, String permission, IdentifiantUsager usager) {
        if (contexte.estLimiteeALEquipe(permission)) {
            equipes.exiger(contexte, permission, equipeResponsable(contexte, usager));
            territoires.exiger(contexte, usager);
        }
    }

    /**
     * La portée de cette permission, puis la preuve que l'usager est inscrit dans l'établissement de la
     * session : l'écriture rattache sa ligne à l'usager et à l'établissement lus sur la preuve.
     */
    @Override
    public UsagerInscrit exigerLEcriture(ContexteAutorisation contexte, String permission, IdentifiantUsager usager) {
        exiger(contexte, permission, usager);
        return UsagerInscrit.exiger(contexte, usager, registres.inscriptions());
    }

    /** Portée de lecture de cette permission, à traduire en clause de requête par le dépôt. */
    public PorteeDeLecture de(ContexteAutorisation contexte, String permission) {
        return equipes.de(contexte, permission);
    }

    private Optional<IdentifiantEquipe> equipeResponsable(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return registres.episodes().episodeOuvertDe(contexte, usager).flatMap(EpisodeSuivi::equipeResponsable);
    }
}
