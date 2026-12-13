package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.application.communication.echanges.ContratDuDepotDesAppelsDeFil;
import ca.vinaitsolution.telesoin.application.communication.echanges.ContratDuDepotDesEchanges;
import ca.vinaitsolution.telesoin.application.usager.ContratDuDepotDesEvaluationsRsipa;
import ca.vinaitsolution.telesoin.application.usager.ContratDuDepotDesFormatsRsipa;
import ca.vinaitsolution.telesoin.application.usager.ContratDuRepertoireRsipaDesUsagers;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotAppelsDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotEchanges;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Fil;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotChangementsDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotFaitsICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesDCI;
import ca.vinaitsolution.telesoin.domain.notification.BoiteDEnvoi;
import ca.vinaitsolution.telesoin.domain.notification.DepotJetonsDAppareil;
import ca.vinaitsolution.telesoin.domain.notification.NotificationsRecues;
import ca.vinaitsolution.telesoin.domain.notification.RecusDeLivraison;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.servicerendu.AppelsTenus;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotLiensDAppel;
import ca.vinaitsolution.telesoin.domain.usager.DepotDoublonsDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DepotEvaluationsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.DepotFormatsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.RepertoireRsipaDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.UsagerApparie;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Contrat des dépôts JPA des interfaces RSIPA, I-CLSC, DCI, et des échanges, sur SQL Server réel (US-609-h9, ADR-0229) :
 * boîte d'envoi, reçus, appareils, appels tenus et leurs liens, changements de situation, doublons, faits I-CLSC,
 * notes à verser au DCI, écritures simultanées comprises; échanges, appels de fil, évaluations, formats et répertoire
 * du RSIPA par leur contrat commun aux doubles en mémoire, chaque appel sous la portée de l'établissement qu'il vise.
 */
@DisplayName("Dépôts JPA des interfaces et des échanges sur SQL Server : contrat commun aux SGBD")
class DepotsDesInterfacesEtEchangesJpaSurSqlServerTest extends ContratJpaSurSqlServer
        implements ContratDesNotificationsEtDesAppels, ContratDesInterfacesEtDesEchanges {

    @Autowired private BoiteDEnvoi boite;
    @Autowired private NotificationsRecues recues;
    @Autowired private RecusDeLivraison recus;
    @Autowired private DepotJetonsDAppareil jetons;
    @Autowired private AppelsTenus appels;
    @Autowired private DepotLiensDAppel liens;
    @Autowired private DepotChangementsDeSituation changements;
    @Autowired private DepotDoublonsDUsagers doublons;
    @Autowired private DepotFaitsICLSC faits;
    @Autowired private SourcesDCI sources;
    @Autowired private DepotEvaluationsRsipa evaluations;
    @Autowired private DepotFormatsRsipa formats;
    @Autowired private RepertoireRsipaDesUsagers repertoire;
    @Autowired private DepotEchanges echanges;
    @Autowired private DepotAppelsDeFil appelsDeFil;

    @Override
    public BoiteDEnvoi boiteDEnvoi() {
        return boite;
    }

    @Override
    public NotificationsRecues notificationsRecues() {
        return recues;
    }

    @Override
    public RecusDeLivraison recusDeLivraison() {
        return recus;
    }

    @Override
    public DepotJetonsDAppareil depotDesJetons() {
        return jetons;
    }

    @Override
    public AppelsTenus appelsTenus() {
        return appels;
    }

    @Override
    public DepotLiensDAppel depotDesLiensDAppel() {
        return liens;
    }

    @Override
    public DepotChangementsDeSituation depotDesChangements() {
        return changements;
    }

    @Override
    public DepotDoublonsDUsagers depotDesDoublons() {
        return doublons;
    }

    @Override
    public DepotFaitsICLSC depotDesFaits() {
        return faits;
    }

    @Override
    public SourcesDCI sourcesDCI() {
        return sources;
    }

    @Override
    public DepotEvaluationsRsipa depotDesEvaluations() {
        return evaluations;
    }

    @Override
    public DepotFormatsRsipa depotDesFormats() {
        return formats;
    }

    @Override
    public DepotEchanges depotDesEchanges() {
        return echanges;
    }

    @Override
    public DepotAppelsDeFil depotDesAppelsDeFil() {
        return appelsDeFil;
    }

    @Nested
    @DisplayName("Contrat du dépôt des échanges")
    class Echanges extends ContratDuDepotDesEchanges {

        @Override
        protected DepotEchanges depot() {
            return sousLaPortee(DepotEchanges.class, echanges);
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return etablissementNeuf();
        }
    }

    @Nested
    @DisplayName("Contrat du dépôt des appels de fil")
    class AppelsDeFil extends ContratDuDepotDesAppelsDeFil {

        @Override
        protected DepotAppelsDeFil depot() {
            return sousLaPortee(DepotAppelsDeFil.class, appelsDeFil);
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return etablissementNeuf();
        }

        @Override
        protected Fil fil(IdentifiantEtablissement etablissement) {
            Fil fil = groupe(etablissement);
            sousLaPortee(DepotEchanges.class, echanges).creer(fil);
            return fil;
        }
    }

    @Nested
    @DisplayName("Contrat du dépôt des évaluations du RSIPA")
    class Evaluations extends ContratDuDepotDesEvaluationsRsipa {

        @Override
        protected DepotEvaluationsRsipa depot() {
            return evaluationsSousLaPortee(evaluations);
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return etablissementNeuf();
        }

        @Override
        protected IdentifiantUsager usager(IdentifiantEtablissement etablissement) {
            return new IdentifiantUsager(UUID.randomUUID());
        }
    }

    @Nested
    @DisplayName("Contrat du dépôt des formats du RSIPA")
    class Formats extends ContratDuDepotDesFormatsRsipa {

        @Override
        protected DepotFormatsRsipa depot() {
            return sousLaPortee(DepotFormatsRsipa.class, formats);
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return etablissementNeuf();
        }
    }

    @Nested
    @DisplayName("Contrat du répertoire des usagers pour le RSIPA")
    class Repertoire extends ContratDuRepertoireRsipaDesUsagers {

        @Override
        protected RepertoireRsipaDesUsagers repertoire() {
            return sousLaPortee(RepertoireRsipaDesUsagers.class, repertoire);
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return etablissementNeuf();
        }

        @Override
        protected UsagerApparie inscrire(IdentifiantEtablissement etablissement, String nom, String prenom,
                                         NumeroAssuranceMaladie nam, Map<String, String> identifiants) {
            IdentifiantUsager usager = usagerNomme(etablissement, prenom, nom, naissance(), nam.valeur());
            identifiantsSources(etablissement, usager, identifiants);
            return new UsagerApparie(usager, nom, prenom, naissance());
        }

        @Override
        protected NumeroAssuranceMaladie nam() {
            return new NumeroAssuranceMaladie(InterfacesEtEchangesDuContratJpa.namValide());
        }
    }
}
