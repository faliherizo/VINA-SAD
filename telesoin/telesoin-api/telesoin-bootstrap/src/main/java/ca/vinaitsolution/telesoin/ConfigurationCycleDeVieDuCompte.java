package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.identite.PolitiqueDesMotsDePasse;
import ca.vinaitsolution.telesoin.application.interfacage.ComptesAuxChangementsDeSituation;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.usager.DelaiDeSuspensionApresLeSuiviParParametre;
import ca.vinaitsolution.telesoin.application.usager.DelaisDeSuspensionApresLeSuivi;
import ca.vinaitsolution.telesoin.application.usager.LireLeCompteDuPortail;
import ca.vinaitsolution.telesoin.application.usager.ReemissionEnLibreService;
import ca.vinaitsolution.telesoin.application.usager.ReemissionEnLibreServiceParParametre;
import ca.vinaitsolution.telesoin.application.usager.ReinitialiserLeSecondFacteurDeLUsager;
import ca.vinaitsolution.telesoin.application.usager.ReprendreLeCompteParLInvitation;
import ca.vinaitsolution.telesoin.application.usager.SuivisDesFiches;
import ca.vinaitsolution.telesoin.application.usager.SuspendreLeCompteDeLUsager;
import ca.vinaitsolution.telesoin.application.usager.TraiterLaFinDesSuivis;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotQuestionsDeRecuperation;
import ca.vinaitsolution.telesoin.domain.identite.DepotSecondsFacteurs;
import ca.vinaitsolution.telesoin.domain.identite.DepotSuspensionsDeComptes;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.identite.MotifDeSuspension;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Le cycle de vie du compte de l'usager (US-645, ADR-0244) : la reprise d'un compte par une invitation réémise, la
 * lecture du compte au dossier, la réinitialisation de son second facteur après vérification d'identité, la suspension
 * à la fin du suivi (paramètre DYN-05) et au décès, branchée ici sur l'interfaçage — qui ne connaît pas les comptes.
 */
@Configuration
public class ConfigurationCycleDeVieDuCompte {

    @Bean
    public ReprendreLeCompteParLInvitation reprendreLeCompteParLInvitation(DepotComptes comptes,
                                                                           DepotInvitationsAuPortailDeLUsager invitations,
                                                                           DepotSecondsFacteurs facteurs,
                                                                           PolitiqueDesMotsDePasse politique,
                                                                           Clock horloge) {
        return new ReprendreLeCompteParLInvitation(new ReprendreLeCompteParLInvitation.Sources(comptes, invitations,
                facteurs), politique, horloge);
    }

    @Bean
    public LireLeCompteDuPortail lireLeCompteDuPortail(DepotComptes comptes, DepotSecondsFacteurs facteurs,
                                                       DepotQuestionsDeRecuperation questions,
                                                       DepotSuspensionsDeComptes suspensions) {
        return new LireLeCompteDuPortail(new LireLeCompteDuPortail.Sources(comptes, facteurs, questions, suspensions));
    }

    @Bean
    public ReinitialiserLeSecondFacteurDeLUsager reinitialiserLeSecondFacteurDeLUsager(
            DepotUsagers usagers, DepotComptes comptes, DepotSecondsFacteurs facteurs,
            DepotQuestionsDeRecuperation questions, EmpreinteMotDePasse empreintes, Clock horloge) {
        return new ReinitialiserLeSecondFacteurDeLUsager(new ReinitialiserLeSecondFacteurDeLUsager.Sources(usagers,
                comptes, facteurs, questions), empreintes, horloge);
    }

    @Bean
    public SuspendreLeCompteDeLUsager suspendreLeCompteDeLUsager(DepotComptes comptes,
                                                                 DepotSuspensionsDeComptes suspensions,
                                                                 DepotInvitationsAuPortailDeLUsager invitations,
                                                                 Clock horloge) {
        return new SuspendreLeCompteDeLUsager(new SuspendreLeCompteDeLUsager.Sources(comptes, suspensions,
                invitations), horloge, UUID::randomUUID);
    }

    /** DYN-05 : le délai de suspension après le dernier épisode, paramètre du module « usager ». */
    @Bean
    public DelaisDeSuspensionApresLeSuivi delaisDeSuspensionApresLeSuivi(ParametresDEtablissement parametres) {
        return new DelaiDeSuspensionApresLeSuiviParParametre(parametres);
    }

    /** DYN-05 : la réémission en libre-service du « mot de passe oublié », désactivée par défaut. */
    @Bean
    public ReemissionEnLibreService reemissionEnLibreService(ParametresDEtablissement parametres) {
        return new ReemissionEnLibreServiceParParametre(parametres);
    }

    @Bean
    public TraiterLaFinDesSuivis traiterLaFinDesSuivis(DepotComptes comptes, DepotSuspensionsDeComptes suspensions,
                                                       SuivisDesFiches suivis, DelaisDeSuspensionApresLeSuivi delais,
                                                       SuspendreLeCompteDeLUsager suspendre, Clock horloge) {
        return new TraiterLaFinDesSuivis(new TraiterLaFinDesSuivis.Sources(comptes, suspensions, suivis, delais),
                suspendre, horloge);
    }

    /** Le décès signalé par l'interface ADT suspend le compte; son annulation par la source lève cette suspension. */
    @Bean
    public ComptesAuxChangementsDeSituation comptesAuxChangementsDeSituation(SuspendreLeCompteDeLUsager suspendre) {
        return new ComptesAuxChangementsDeSituation() {
            @Override
            public void deces(ContexteAutorisation contexte, IdentifiantUsager usager, UUID changement) {
                suspendre.suspendre(contexte, usager, MotifDeSuspension.DECES, changement);
            }

            @Override
            public void decesAnnule(ContexteAutorisation contexte, IdentifiantUsager usager, UUID changement) {
                suspendre.lever(contexte, usager, MotifDeSuspension.DECES, Optional.of(changement));
            }
        };
    }
}
