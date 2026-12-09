package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.antivirus.ControleAntivirus;
import ca.vinaitsolution.telesoin.application.communication.echanges.AppelerDansUnFil;
import ca.vinaitsolution.telesoin.application.communication.echanges.ConsulterLesEchanges;
import ca.vinaitsolution.telesoin.application.communication.echanges.EchangerDansUnFil;
import ca.vinaitsolution.telesoin.application.communication.echanges.GererLesGroupesDEchange;
import ca.vinaitsolution.telesoin.application.communication.echanges.ParticipantsDesEchanges;
import ca.vinaitsolution.telesoin.application.communication.echanges.SourcesDesEchanges;
import ca.vinaitsolution.telesoin.application.identite.ChargementDesRoles;
import ca.vinaitsolution.telesoin.application.planification.PermissionsConnuesDesComptes;
import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.communication.EmetteurJetonMedia;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotAppelsDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotEchanges;
import ca.vinaitsolution.telesoin.domain.communication.echanges.EntrepotDesPiecesDEchange;
import ca.vinaitsolution.telesoin.domain.communication.echanges.PartenairesDesEchanges;
import ca.vinaitsolution.telesoin.domain.identite.DepotAttributionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartenaires;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.EmetteurJetonAvecRelais;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.RelaisTurn;
import ca.vinaitsolution.telesoin.infrastructure.web.EchangesController;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Échanges sécurisés entre intervenants et avec les partenaires (addenda 1, Q35; ADR-0182) : leurs sources, leurs cas
 * d'utilisation, et les deux adaptateurs tenus à la racine de composition — les partenaires admissibles, lus du
 * répertoire, et l'entrepôt des pièces, celui des documents de l'établissement.
 */
@Configuration
public class ConfigurationEchanges {

    /** La permission qui ouvre les échanges entre intervenants (ADR-0182). */
    private static final String PERMISSION_D_ECHANGER = "communication.echanges.participer";

    @Bean
    public PartenairesDesEchanges partenairesDesEchanges(DepotPartenaires partenaires) {
        return new PartenairesPourLesEchanges(partenaires);
    }

    @Bean
    public EntrepotDesPiecesDEchange entrepotDesPiecesDEchange(EntrepotDeDocuments entrepot) {
        return new PiecesDEchangeALEntrepot(entrepot);
    }

    /**
     * Les sources des échanges, tenues hors de la couche application : un record de celle-ci exposé comme composant
     * serait mandaté par la garde des modules, qui ne sait pas étendre une classe finale.
     */
    public record Sources(SourcesDesEchanges sources) {
    }

    @Bean
    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public Sources sourcesDesEchanges(DepotEchanges echanges, DepotAppelsDeFil appels,
                                                 DepotOrganisation organisation, DepotComptes comptes,
                                                 ChargementDesRoles roles, DepotAttributionsDeRoles attributions,
                                                 PartenairesDesEchanges partenaires,
                                                 EntrepotDesPiecesDEchange entrepot, ChiffrementDesDonnees chiffrement,
                                                 ControleAntivirus antivirus, Clock horloge) {
        return new Sources(new SourcesDesEchanges(new SourcesDesEchanges.Depots(echanges, appels),
                new SourcesDesEchanges.Annuaire(organisation, comptes, participants(roles, attributions, comptes),
                        partenaires),
                new SourcesDesEchanges.Pieces(entrepot, chiffrement, antivirus),
                new SourcesDesEchanges.Temps(horloge, UUID::randomUUID)));
    }

    /** Qui détient la permission d'entrer aux échanges, résolue comme à la connexion : rôles de départ et attribués. */
    private static ParticipantsDesEchanges participants(ChargementDesRoles roles, DepotAttributionsDeRoles attributions,
                                                        DepotComptes comptes) {
        PermissionsConnuesDesComptes permissions = new PermissionsConnuesDesComptes(roles, attributions, comptes);
        return (contexte, compte) -> permissions.detient(contexte, compte, PERMISSION_D_ECHANGER);
    }

    @Bean
    public ConsulterLesEchanges consulterLesEchanges(Sources sources) {
        return new ConsulterLesEchanges(sources.sources());
    }

    @Bean
    public EchangerDansUnFil echangerDansUnFil(Sources sources) {
        return new EchangerDansUnFil(sources.sources());
    }

    @Bean
    public GererLesGroupesDEchange gererLesGroupesDEchange(Sources sources) {
        return new GererLesGroupesDEchange(sources.sources());
    }

    /** Le jeton part avec les accès au relais TURN de son participant, comme celui des appels avec l'usager. */
    @Bean
    public AppelerDansUnFil appelerDansUnFil(Sources sources, EmetteurJetonMedia emetteur, RelaisTurn relais) {
        return new AppelerDansUnFil(sources.sources(), new EmetteurJetonAvecRelais(emetteur, relais));
    }

    @Bean
    public EchangesController.CasDesEchanges casDesEchanges(ConsulterLesEchanges consulter,
                                                           EchangerDansUnFil echanger,
                                                           GererLesGroupesDEchange gerer,
                                                           AppelerDansUnFil appeler) {
        return new EchangesController.CasDesEchanges(consulter, echanger, gerer, appeler);
    }
}
