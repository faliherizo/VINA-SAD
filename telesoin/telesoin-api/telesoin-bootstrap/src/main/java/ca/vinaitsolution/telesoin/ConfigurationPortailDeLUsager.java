package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.usager.ConsentementAuPortail;
import ca.vinaitsolution.telesoin.application.usager.ConsentementAuPortailParFinalite;
import ca.vinaitsolution.telesoin.application.usager.ConsulterLePortailDeLUsager;
import ca.vinaitsolution.telesoin.application.usager.DureeDesInvitationsParParametre;
import ca.vinaitsolution.telesoin.application.usager.DureesDesInvitations;
import ca.vinaitsolution.telesoin.application.usager.InviterAuPortail;
import ca.vinaitsolution.telesoin.application.usager.LierUnProche;
import ca.vinaitsolution.telesoin.application.usager.RevoquerLInvitationAuPortail;
import ca.vinaitsolution.telesoin.domain.consentement.DepotDeclarationsDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.usager.AleaDesInvitations;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.infrastructure.securite.AleaCryptographiqueDesInvitations;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Le portail de l'usager côté personnel (US-642, ADR-0244) : l'invitation à usage unique de l'usager ou d'un proche,
 * sa révocation, la liaison des comptes de proches aidants. L'activation, qui ouvre le compte, vient avec US-643.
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

    @Bean
    public InviterAuPortail inviterAuPortail(DepotInvitationsAuPortailDeLUsager invitations, DepotUsagers usagers,
                                             DepotComptes comptes, ConsulterLesReferentiels referentiels,
                                             ConsentementAuPortail consentement, DureesDesInvitations durees,
                                             AleaDesInvitations alea, Clock horloge) {
        return new InviterAuPortail(new InviterAuPortail.Sources(invitations, usagers, comptes, referentiels),
                new InviterAuPortail.Regles(consentement, durees, alea, horloge));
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
                                                                   Clock horloge) {
        return new ConsulterLePortailDeLUsager(new ConsulterLePortailDeLUsager.Sources(invitations, usagers,
                consentements, comptes, referentiels), horloge);
    }

    @Bean
    public LierUnProche lierUnProche(DepotUsagers usagers, DepotComptes comptes, DepotConsentements consentements,
                                     ConsulterLesReferentiels referentiels, Clock horloge) {
        return new LierUnProche(new LierUnProche.Sources(usagers, comptes, consentements, referentiels), horloge);
    }
}
