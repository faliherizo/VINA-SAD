package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.identite.EnrolerLeSecondFacteurALActivation;
import ca.vinaitsolution.telesoin.application.identite.GererLeSecondFacteur;
import ca.vinaitsolution.telesoin.application.identite.ImpositionsDuSecondFacteur;
import ca.vinaitsolution.telesoin.application.identite.JournalDesAuthentifications;
import ca.vinaitsolution.telesoin.application.identite.PolitiqueDesMotsDePasse;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.usager.ActiverLeCompteDuPortail;
import ca.vinaitsolution.telesoin.application.usager.LireLeCompteDuPortail;
import ca.vinaitsolution.telesoin.application.usager.OuvrirLeCompteInvite;
import ca.vinaitsolution.telesoin.application.usager.ReprendreLeCompteParLInvitation;
import ca.vinaitsolution.telesoin.application.usager.SecondFacteurDeLUsager;
import ca.vinaitsolution.telesoin.application.usager.SecondFacteurDeLUsagerParParametre;
import ca.vinaitsolution.telesoin.application.usager.SecondFacteurImposeALActivation;
import ca.vinaitsolution.telesoin.application.usager.SituationsDesUsagers;
import ca.vinaitsolution.telesoin.application.usager.UniteDeLActivation;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.usager.ConsentementAuPortail;
import ca.vinaitsolution.telesoin.application.usager.ConsentementAuPortailParFinalite;
import ca.vinaitsolution.telesoin.application.usager.ConsulterLePortailDeLUsager;
import ca.vinaitsolution.telesoin.application.usager.DureeDesInvitationsParParametre;
import ca.vinaitsolution.telesoin.application.usager.DureesDesInvitations;
import ca.vinaitsolution.telesoin.application.usager.InviterAuPortail;
import ca.vinaitsolution.telesoin.application.usager.LierUnProche;
import ca.vinaitsolution.telesoin.application.usager.RemettreLInvitation;
import ca.vinaitsolution.telesoin.application.usager.RevoquerLInvitationAuPortail;
import ca.vinaitsolution.telesoin.domain.consentement.DepotDeclarationsDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.usager.AleaDesInvitations;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotRepresentations;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.infrastructure.securite.AleaCryptographiqueDesInvitations;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Le portail de l'usager côté personnel (US-642, ADR-0244) : l'invitation à usage unique de l'usager ou d'un proche,
 * sa révocation, la liaison des comptes de proches aidants; et, côté usager, l'activation qui ouvre le compte et
 * l'enrôlement de son second facteur (US-643).
 */
@Configuration
public class ConfigurationPortailDeLUsager {

    @Bean
    public AleaDesInvitations aleaDesInvitations() {
        return new AleaCryptographiqueDesInvitations();
    }

    /** DYN-05 : la durée de vie d'une invitation, paramètre du module « usager ». */
    @Bean
    public DureesDesInvitations dureesDesInvitations(ParametresDEtablissement parametres) {
        return new DureeDesInvitationsParParametre(parametres);
    }

    @Bean
    public ConsentementAuPortail consentementAuPortail(ConsulterLesReferentiels referentiels,
                                                       DepotDeclarationsDeConsentement declarations) {
        return new ConsentementAuPortailParFinalite(referentiels, declarations);
    }

    /** US-644 : la remise par les canaux choisis vient de {@link ConfigurationRemiseDesInvitations}. */
    @Bean
    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public InviterAuPortail inviterAuPortail(DepotInvitationsAuPortailDeLUsager invitations, DepotUsagers usagers,
                                             DepotComptes comptes, ConsulterLesReferentiels referentiels,
                                             ConsentementAuPortail consentement, DureesDesInvitations durees,
                                             AleaDesInvitations alea, Clock horloge, RemettreLInvitation remettre,
                                             SituationsDesUsagers situations) {
        return new InviterAuPortail(new InviterAuPortail.Sources(invitations, usagers, comptes, referentiels),
                new InviterAuPortail.Regles(consentement, durees, alea, horloge, situations), remettre);
    }

    @Bean
    public RevoquerLInvitationAuPortail revoquerLInvitationAuPortail(DepotInvitationsAuPortailDeLUsager invitations,
                                                                     Clock horloge) {
        return new RevoquerLInvitationAuPortail(invitations, horloge);
    }

    @Bean
    public ConsulterLePortailDeLUsager consulterLePortailDeLUsager(DepotInvitationsAuPortailDeLUsager invitations,
                                                                   DepotUsagers usagers,
                                                                   DepotConsentements consentements,
                                                                   DepotComptes comptes,
                                                                   ConsulterLesReferentiels referentiels,
                                                                   LireLeCompteDuPortail compte, Clock horloge) {
        return new ConsulterLePortailDeLUsager(new ConsulterLePortailDeLUsager.Sources(invitations, usagers,
                consentements, comptes, referentiels, compte), horloge);
    }

    @Bean
    public LierUnProche lierUnProche(DepotUsagers usagers, DepotComptes comptes, DepotConsentements consentements,
                                     ConsulterLesReferentiels referentiels, Clock horloge) {
        return new LierUnProche(new LierUnProche.Sources(usagers, comptes, consentements, referentiels), horloge);
    }

    /** DYN-05 (US-643) : le second facteur proposé ou imposé à l'activation, paramètre du module « usager ». */
    @Bean
    public SecondFacteurDeLUsager secondFacteurDeLUsager(ParametresDEtablissement parametres) {
        return new SecondFacteurDeLUsagerParParametre(parametres);
    }

    /** US-643 : le second facteur imposé à un compte à son ouverture, relu à chaque connexion. */
    @Bean
    public ImpositionsDuSecondFacteur impositionsDuSecondFacteur(DepotInvitationsAuPortailDeLUsager invitations) {
        return new SecondFacteurImposeALActivation(invitations);
    }

    @Bean
    public OuvrirLeCompteInvite ouvrirLeCompteInvite(DepotComptes comptes, DepotConsentements consentements,
                                                     DepotInvitationsAuPortailDeLUsager invitations,
                                                     DepotRepresentations representations,
                                                     PolitiqueDesMotsDePasse politique, Clock horloge) {
        return new OuvrirLeCompteInvite(new OuvrirLeCompteInvite.Sources(comptes, consentements, invitations,
                representations), politique, horloge);
    }

    /** Une transaction par activation : l'essai faux compté s'écrit, la réussite s'écrit tout entière ou pas du tout. */
    @Bean
    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public ActiverLeCompteDuPortail activerLeCompteDuPortail(DepotInvitationsAuPortailDeLUsager invitations,
                                                             DepotUsagers usagers, DepotComptes comptes,
                                                             OuvrirLeCompteInvite ouverture,
                                                             ReprendreLeCompteParLInvitation reprise,
                                                             SecondFacteurDeLUsager secondFacteur,
                                                             AleaDesInvitations alea, TransactionTemplate transactions,
                                                             JournalDesAuthentifications journal, Clock horloge) {
        UniteDeLActivation unite = new UniteDeLActivation() {
            @Override
            public <T> T executer(java.util.function.Supplier<T> travail) {
                return transactions.execute(statut -> travail.get());
            }
        };
        return new ActiverLeCompteDuPortail(new ActiverLeCompteDuPortail.Sources(invitations, usagers, comptes),
                new ActiverLeCompteDuPortail.Regles(ouverture, reprise, secondFacteur, alea, unite, journal, horloge));
    }

    @Bean
    public EnrolerLeSecondFacteurALActivation enrolerLeSecondFacteurALActivation(DepotComptes comptes,
                                                                                 GererLeSecondFacteur secondFacteur) {
        return new EnrolerLeSecondFacteurALActivation(comptes, secondFacteur);
    }
}
