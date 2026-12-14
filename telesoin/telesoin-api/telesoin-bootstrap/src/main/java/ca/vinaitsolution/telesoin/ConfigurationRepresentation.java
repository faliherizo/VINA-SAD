package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.cyclevie.CyclesDeVie;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.tache.TachesDesAvisDeRepresentation;
import ca.vinaitsolution.telesoin.application.usager.AvisALEquipe;
import ca.vinaitsolution.telesoin.application.usager.ConsignerLInaptitude;
import ca.vinaitsolution.telesoin.application.usager.ConsulterLaRepresentation;
import ca.vinaitsolution.telesoin.application.usager.DesignerUnRepresentant;
import ca.vinaitsolution.telesoin.application.usager.InviterAuPortail;
import ca.vinaitsolution.telesoin.application.usager.ReglesDeLaRepresentation;
import ca.vinaitsolution.telesoin.application.usager.ReglesDeLaRepresentationParParametres;
import ca.vinaitsolution.telesoin.application.usager.SituationsDesUsagers;
import ca.vinaitsolution.telesoin.application.usager.SuspendreLeCompteDeLUsager;
import ca.vinaitsolution.telesoin.application.usager.TenirLaRepresentation;
import ca.vinaitsolution.telesoin.application.usager.TraiterLesRepresentations;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.tache.DepotTaches;
import ca.vinaitsolution.telesoin.domain.usager.DepotInaptitudes;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotRepresentations;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * La représentation de l'usager inapte ou mineur (US-646, ADR-0263) : la situation de l'usager (inaptitude, seuil
 * d'âge DYN-05), la désignation et la tenue du représentant, l'inaptitude consignée, et le traitement quotidien qui
 * avise l'équipe par une tâche.
 */
@Configuration
public class ConfigurationRepresentation {

    /** DYN-05 : seuil d'âge, délai et préavis de revue, accès du parent, retrait à l'échéance. */
    @Bean
    public ReglesDeLaRepresentation reglesDeLaRepresentation(ParametresDEtablissement parametres) {
        return new ReglesDeLaRepresentationParParametres(parametres);
    }

    @Bean
    public SituationsDesUsagers situationsDesUsagers(DepotInaptitudes inaptitudes, ReglesDeLaRepresentation regles,
                                                     ParametresDEtablissement calendrier) {
        return new SituationsDesUsagers(inaptitudes, regles, calendrier);
    }

    @Bean
    public DesignerUnRepresentant designerUnRepresentant(DepotUsagers usagers, DepotComptes comptes,
                                                         DepotConsentements consentements,
                                                         DepotRepresentations representations,
                                                         ConsulterLesReferentiels referentiels,
                                                         SituationsDesUsagers situations, InviterAuPortail inviter) {
        return new DesignerUnRepresentant(new DesignerUnRepresentant.Sources(usagers, comptes, consentements,
                representations, referentiels), situations, inviter, UUID::randomUUID);
    }

    @Bean
    public TenirLaRepresentation tenirLaRepresentation(DepotUsagers usagers, DepotRepresentations representations,
                                                       DepotConsentements consentements,
                                                       DepotInvitationsAuPortailDeLUsager invitations,
                                                       ConsulterLesReferentiels referentiels,
                                                       SituationsDesUsagers situations) {
        return new TenirLaRepresentation(new TenirLaRepresentation.Sources(usagers, representations, consentements,
                invitations, referentiels), situations);
    }

    @Bean
    public ConsignerLInaptitude consignerLInaptitude(DepotUsagers usagers, DepotInaptitudes inaptitudes,
                                                     SuspendreLeCompteDeLUsager suspendre,
                                                     SituationsDesUsagers situations) {
        return new ConsignerLInaptitude(new ConsignerLInaptitude.Sources(usagers, inaptitudes), suspendre, situations,
                UUID::randomUUID);
    }

    @Bean
    public ConsulterLaRepresentation consulterLaRepresentation(DepotUsagers usagers,
                                                               DepotRepresentations representations,
                                                               DepotInaptitudes inaptitudes,
                                                               SituationsDesUsagers situations) {
        return new ConsulterLaRepresentation(new ConsulterLaRepresentation.Sources(usagers, representations,
                inaptitudes), situations);
    }

    /** L'avis à l'équipe fait tâche, confiée à l'équipe de l'épisode ouvert ou à qui a désigné le représentant. */
    @Bean
    public AvisALEquipe avisALEquipe(DepotTaches taches, DepotEpisodesSuivi episodes, CyclesDeVie cycles,
                                     TraductionDesLibelles libelles, ParametresDEtablissement calendrier) {
        return new TachesDesAvisDeRepresentation(taches, episodes, new TachesDesAvisDeRepresentation.Regles(cycles, libelles,
                calendrier));
    }

    @Bean
    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public TraiterLesRepresentations traiterLesRepresentations(DepotRepresentations representations,
                                                               DepotUsagers usagers,
                                                               DepotConsentements consentements,
                                                               DepotInvitationsAuPortailDeLUsager invitations,
                                                               ConsulterLesReferentiels referentiels,
                                                               SituationsDesUsagers situations, AvisALEquipe avis) {
        return new TraiterLesRepresentations(new TraiterLesRepresentations.Sources(representations, usagers,
                consentements, invitations, referentiels), situations, avis);
    }
}
