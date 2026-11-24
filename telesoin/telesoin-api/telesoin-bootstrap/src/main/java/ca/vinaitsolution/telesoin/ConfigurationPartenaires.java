package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.partenaire.DisponibilitesDesPartenaires;
import ca.vinaitsolution.telesoin.application.partenaire.GererLeRepertoireDesPartenaires;
import ca.vinaitsolution.telesoin.application.partenaire.InviterLesPartenaires;
import ca.vinaitsolution.telesoin.application.partenaire.PartagerLesPieces;
import ca.vinaitsolution.telesoin.application.partenaire.PartenairesPourLesAutresModules;
import ca.vinaitsolution.telesoin.application.partenaire.PiecesDeposeesParLesPartenaires;
import ca.vinaitsolution.telesoin.application.partenaire.PortailDuPartenaire;
import ca.vinaitsolution.telesoin.application.partenaire.ServicesDeclaresParLesPartenaires;
import ca.vinaitsolution.telesoin.application.partenaire.SourcesDesPartenaires;
import ca.vinaitsolution.telesoin.application.partenaire.SuivreLesMandatsDesPartenaires;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotDisponibilitesDesPartenaires;
import ca.vinaitsolution.telesoin.domain.consentement.ConsentementsParFinalite;
import ca.vinaitsolution.telesoin.domain.demande.DepotDemandes;
import ca.vinaitsolution.telesoin.domain.demande.DepotOrientations;
import ca.vinaitsolution.telesoin.domain.demande.PartenairesDestinataires;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partenaire.AnalyseurDeFichiers;
import ca.vinaitsolution.telesoin.domain.partenaire.CourrierDesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotInvitationsAuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotMandats;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartagesDePieces;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPiecesDeposees;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotServicesDeclares;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.piecejointe.DepotPiecesJointes;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.servicerendu.MandatsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.infrastructure.documents.AnalyseurDeFichiersNonBranche;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Partenaires, portail partenaire et mandats (critères 2.4 et 8.1 à 8.6 du Devis, ADR-0047). Le calendrier est
 * celui de l'établissement, les identifiants aléatoires : les essais les remplacent.
 *
 * <p>Le module répond aussi aux ports que déclarent les demandes (le partenaire destinataire d'une orientation)
 * et les services rendus (les mandats de la personne), s'il est actif dans l'établissement : sans lui, aucun
 * partenaire n'est connu et personne n'a de mandat.
 */
@Configuration
public class ConfigurationPartenaires {

    static final CleDeModule MODULE = new CleDeModule("partenaires");

    private final SourcesDesPartenaires sources;

    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public ConfigurationPartenaires(DepotPartenaires partenaires, DepotMandats mandats, DepotDemandes demandes,
                                    DepotOrientations orientations, DepotUsagers usagers, DepotOrganisation organisation,
                                    DepotComptes comptes, ConsentementsParFinalite consentements,
                                    ConsulterLesReferentiels referentiels, CalendrierDesEtablissements calendrier) {
        this.sources = new SourcesDesPartenaires(partenaires, mandats, new SourcesDesPartenaires.Ailleurs(demandes,
                orientations, usagers, organisation, comptes, consentements), referentiels, calendrier,
                UUID::randomUUID);
    }

    @Bean
    public GererLeRepertoireDesPartenaires gererLeRepertoireDesPartenaires() {
        return new GererLeRepertoireDesPartenaires(sources);
    }

    @Bean
    public SuivreLesMandatsDesPartenaires suivreLesMandatsDesPartenaires() {
        return new SuivreLesMandatsDesPartenaires(sources);
    }

    @Bean
    public PortailDuPartenaire portailDuPartenaire() {
        return new PortailDuPartenaire(sources);
    }

    /** Les disponibilités déclarées par les partenaires (critère 8.4, ADR-0077). */
    @Bean
    public DisponibilitesDesPartenaires disponibilitesDesPartenaires(DepotDisponibilitesDesPartenaires depot) {
        return new DisponibilitesDesPartenaires(sources, depot);
    }

    /** Les pièces jointes ouvertes aux partenaires (critères 8.2 et 8.4, ADR-0080). */
    @Bean
    public PartagerLesPieces partagerLesPieces(DepotPartagesDePieces partages, DepotPiecesJointes pieces,
                                               EntrepotDeDocuments entrepot, ChiffrementDesDonnees chiffrement,
                                               ConsulterLesReferentiels referentiels) {
        return new PartagerLesPieces(sources, partages, new PiecesDuDossierPourLesPartenaires(
                new PiecesDuDossierPourLesPartenaires.Stockage(pieces, entrepot, chiffrement), referentiels));
    }

    /** Les services rendus hors plan, déclarés par les partenaires (critère 8.5, ADR-0081). */
    @Bean
    public ServicesDeclaresParLesPartenaires servicesDeclaresParLesPartenaires(DepotServicesDeclares services) {
        return new ServicesDeclaresParLesPartenaires(sources, services);
    }

    /**
     * L'analyse antivirus des pièces déposées par les partenaires (critère 8.4, ADR-0089) : aucun analyseur n'est
     * choisi par l'organisme; celui-ci répond « non analysé ». Brancher un antivirus remplace ce seul bean.
     */
    @Bean
    public AnalyseurDeFichiers analyseurDeFichiers() {
        return new AnalyseurDeFichiersNonBranche();
    }

    /** Les pièces déposées par les partenaires, en quarantaine (critère 8.4, ADR-0089). */
    @Bean
    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public PiecesDeposeesParLesPartenaires piecesDeposeesParLesPartenaires(DepotPiecesDeposees depots,
                                                                           AnalyseurDeFichiers analyseur,
                                                                           DepotPiecesJointes pieces,
                                                                           EntrepotDeDocuments entrepot,
                                                                           ChiffrementDesDonnees chiffrement,
                                                                           ConsulterLesReferentiels referentiels) {
        return new PiecesDeposeesParLesPartenaires(sources, depots, new PiecesDeposeesParLesPartenaires.Reception(
                analyseur, new DossierPourLesPiecesDeposeesParLesPartenaires(
                        new PiecesDuDossierPourLesPartenaires.Stockage(pieces, entrepot, chiffrement), referentiels)));
    }

    /** Invitations par courriel au portail partenaire (critère 8.6, ADR-0059). */
    @Bean
    public InviterLesPartenaires inviterLesPartenaires(DepotEtablissements etablissements, GardeDesModules garde,
                                                       CourrierDesPartenaires courrier,
                                                       DepotInvitationsAuPortail invitations) {
        return new InviterLesPartenaires(sources, new InviterLesPartenaires.Envoi(etablissements, portailOffert(garde),
                courrier, invitations));
    }

    /** Le portail est offert là où le module « partenaires » est actif. */
    static InviterLesPartenaires.PortailOffert portailOffert(GardeDesModules garde) {
        return contexte -> garde.estActif(contexte, MODULE);
    }

    /** Le partenaire destinataire d'une orientation de demande (critère 2.4). */
    @Bean
    public PartenairesDestinataires partenairesDestinataires(GardeDesModules garde) {
        return partenairesDestinataires(new PartenairesPourLesAutresModules(sources), garde);
    }

    static PartenairesDestinataires partenairesDestinataires(PartenairesPourLesAutresModules repertoire,
                                                             GardeDesModules garde) {
        return (contexte, partenaire) -> garde.estActif(contexte, MODULE)
                ? repertoire.destinataire(contexte, partenaire) : Optional.empty();
    }

    /** Les mandats de la personne, pour la confirmation d'un service par le partenaire (critère 8.5). */
    @Bean
    public MandatsDesPartenaires mandatsDesPartenaires(GardeDesModules garde) {
        return mandatsDesPartenaires(new PartenairesPourLesAutresModules(sources), garde);
    }

    static MandatsDesPartenaires mandatsDesPartenaires(PartenairesPourLesAutresModules repertoire,
                                                       GardeDesModules garde) {
        return contexte -> garde.estActif(contexte, MODULE) ? repertoire.mandatsDeLaPersonne(contexte).stream()
                .map(ConfigurationPartenaires::confie).toList() : List.of();
    }

    private static MandatsDesPartenaires.MandatConfie confie(Mandat mandat) {
        return new MandatsDesPartenaires.MandatConfie(mandat.demande(), mandat.equipe(), mandat.confieLe(),
                mandat.fin().map(Mandat.Fin::le));
    }
}
