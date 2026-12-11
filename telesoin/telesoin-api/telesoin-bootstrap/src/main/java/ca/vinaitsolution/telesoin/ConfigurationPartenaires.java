package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.antivirus.ControleAntivirus;
import ca.vinaitsolution.telesoin.application.facturation.FaitsAvecLesServicesDeclares;
import ca.vinaitsolution.telesoin.application.partenaire.AdministrerLesReglesDesTypes;
import ca.vinaitsolution.telesoin.application.partenaire.AvisDesDemandesConfiees;
import ca.vinaitsolution.telesoin.application.partenaire.AvisDesPiecesDeposees;
import ca.vinaitsolution.telesoin.application.partenaire.AvisDesPiecesPartagees;
import ca.vinaitsolution.telesoin.application.partenaire.AvisDesPlansPartages;
import ca.vinaitsolution.telesoin.application.partenaire.AvisDesServicesDeclares;
import ca.vinaitsolution.telesoin.application.partenaire.ConsulterLHistoriqueDesEchanges;
import ca.vinaitsolution.telesoin.application.partenaire.DisponibilitesDesPartenaires;
import ca.vinaitsolution.telesoin.application.partenaire.GererLeRepertoireDesPartenaires;
import ca.vinaitsolution.telesoin.application.partenaire.InviterLesPartenaires;
import ca.vinaitsolution.telesoin.application.partenaire.LireLesPlansPartages;
import ca.vinaitsolution.telesoin.application.partenaire.PartagerLesPieces;
import ca.vinaitsolution.telesoin.application.partenaire.PartagerLesPlans;
import ca.vinaitsolution.telesoin.application.partenaire.PartenairesDesPlansAuDossier;
import ca.vinaitsolution.telesoin.application.partenaire.PartenairesPourLesAutresModules;
import ca.vinaitsolution.telesoin.application.partenaire.PiecesDeposeesParLesPartenaires;
import ca.vinaitsolution.telesoin.application.partenaire.PortailDuPartenaire;
import ca.vinaitsolution.telesoin.application.partenaire.ServicesDeclaresParLesPartenaires;
import ca.vinaitsolution.telesoin.application.partenaire.SourceDesAvis;
import ca.vinaitsolution.telesoin.application.partenaire.SourcesDesAvis;
import ca.vinaitsolution.telesoin.application.partenaire.SourcesDesPartenaires;
import ca.vinaitsolution.telesoin.application.partenaire.SuivreLesMandatsDesPartenaires;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.servicerendu.RattacherLesServicesDeclares;
import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.consentement.ConsentementsParFinalite;
import ca.vinaitsolution.telesoin.domain.continuite.TransactionUnique;
import ca.vinaitsolution.telesoin.domain.demande.DepotDemandes;
import ca.vinaitsolution.telesoin.domain.demande.DepotOrientations;
import ca.vinaitsolution.telesoin.domain.demande.PartenairesDestinataires;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotSecondsFacteurs;
import ca.vinaitsolution.telesoin.domain.identite.SecondFacteur;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.CourrierDesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotDisponibilitesDesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotInvitationsAuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotMandats;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartagesDePieces;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPiecesDeposees;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPlansPartages;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotReglesDesTypes;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotServicesDeclares;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.SecondsFacteursDesComptes;
import ca.vinaitsolution.telesoin.domain.partenaire.ServicesRendusDesServicesDeclares;
import ca.vinaitsolution.telesoin.domain.piecejointe.DepotPiecesJointes;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.servicerendu.MandatsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceDeclareReconnu;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.RessourcesDesMilieuxDeVie;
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
    private static final CleDeModule FACTURATION = new CleDeModule("facturation");

    private final SourcesDesPartenaires sources;

    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public ConfigurationPartenaires(DepotPartenaires partenaires, DepotMandats mandats, DepotDemandes demandes,
                                    DepotOrientations orientations, DepotUsagers usagers, DepotOrganisation organisation,
                                    DepotComptes comptes, ConsentementsParFinalite consentements,
                                    ConsulterLesReferentiels referentiels, CalendrierDesEtablissements calendrier,
                                    DepotReglesDesTypes reglesDesTypes, DepotSecondsFacteurs secondsFacteurs) {
        this.sources = new SourcesDesPartenaires(partenaires, mandats, new SourcesDesPartenaires.Ailleurs(demandes,
                orientations, usagers, organisation, comptes, consentements), referentiels, calendrier,
                UUID::randomUUID, new SourcesDesPartenaires.ReglesParType(reglesDesTypes,
                secondsFacteurs(secondsFacteurs)));
    }

    /** Le second facteur qu'une règle de type peut exiger (ADR-0141) : un facteur actif sur le compte de connexion. */
    static SecondsFacteursDesComptes secondsFacteurs(DepotSecondsFacteurs depot) {
        return compte -> depot.parCompte(compte).filter(SecondFacteur::estActif).isPresent();
    }

    /** Les règles et accès propres à chaque type de prestataire (critère 8.3, ADR-0141). */
    @Bean
    public AdministrerLesReglesDesTypes administrerLesReglesDesTypes(DepotPiecesJointes pieces,
                                                                     EntrepotDeDocuments entrepot,
                                                                     ChiffrementDesDonnees chiffrement,
                                                                     ConsulterLesReferentiels referentiels) {
        return new AdministrerLesReglesDesTypes(sources, new DossierPourLesPiecesDeposeesParLesPartenaires(
                new PiecesDuDossierPourLesPartenaires.Stockage(pieces, entrepot, chiffrement), referentiels));
    }

    @Bean
    public GererLeRepertoireDesPartenaires gererLeRepertoireDesPartenaires() {
        return new GererLeRepertoireDesPartenaires(sources);
    }

    @Bean
    public SuivreLesMandatsDesPartenaires suivreLesMandatsDesPartenaires() {
        return new SuivreLesMandatsDesPartenaires(sources);
    }

    /**
     * Le portail, avisant des modifications de l'établissement (critère 8.6, US-617, ADR-0218) : chaque source inscrite
     * comme composant {@link SourceDesAvis} s'y ajoute, sans qu'aucune autre change.
     */
    @Bean
    public PortailDuPartenaire portailDuPartenaire(List<SourceDesAvis> sourcesDesAvis) {
        return new PortailDuPartenaire(sources, new SourcesDesAvis(sourcesDesAvis));
    }

    /** La priorité ou l'échéance d'une demande confiée, changée après le mandat (US-617). */
    @Bean
    public SourceDesAvis avisDesDemandesConfiees() {
        return new AvisDesDemandesConfiees(sources.ailleurs().demandes());
    }

    /** Une pièce partagée avec le partenaire, ou retirée du partage (US-617). */
    @Bean
    public SourceDesAvis avisDesPiecesPartagees(DepotPartagesDePieces partages) {
        return new AvisDesPiecesPartagees(partages);
    }

    /** La décision sur une pièce déposée par le partenaire (US-617). */
    @Bean
    public SourceDesAvis avisDesPiecesDeposees(DepotPiecesDeposees depots) {
        return new AvisDesPiecesDeposees(depots);
    }

    /** La décision sur un service déclaré par le partenaire (US-617). */
    @Bean
    public SourceDesAvis avisDesServicesDeclares(DepotServicesDeclares services) {
        return new AvisDesServicesDeclares(services);
    }

    /** Une nouvelle version d'un plan partagé avec le partenaire (US-617). */
    @Bean
    public SourceDesAvis avisDesPlansPartages(DepotPlansPartages depot, PlansPourLesPartenaires plans) {
        return new AvisDesPlansPartages(depot, plans);
    }

    /** L'historique des échanges avec les partenaires, par demande (addenda 2, Q21, US-599). */
    @Bean
    public ConsulterLHistoriqueDesEchanges consulterLHistoriqueDesEchanges(DepotPartagesDePieces partages,
                                                                           DepotPiecesDeposees depots,
                                                                           DepotPiecesJointes pieces,
                                                                           EntrepotDeDocuments entrepot,
                                                                           ChiffrementDesDonnees chiffrement,
                                                                           ConsulterLesReferentiels referentiels) {
        return new ConsulterLHistoriqueDesEchanges(sources, partages, depots, new PiecesDuDossierPourLesPartenaires(
                new PiecesDuDossierPourLesPartenaires.Stockage(pieces, entrepot, chiffrement), referentiels));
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

    /** Les partenaires nommés aux plans et leur accès en lecture seule, côté établissement (addenda 1, Q18; ADR-0178). */
    @Bean
    public PartagerLesPlans partagerLesPlans(DepotPlansPartages depot, PlansPourLesPartenaires plans) {
        return new PartagerLesPlans(sources, depot, plans);
    }

    /** Les partenaires des plans d'un usager, dans la chronologie et l'export du dossier (ADR-0178). */
    @Bean
    public PartenairesDesPlansAuDossier partenairesDesPlansAuDossier(DepotPlansPartages depot,
                                                                     PlansPourLesPartenaires plans) {
        return new PartenairesDesPlansAuDossier(sources, depot, plans);
    }

    /** Les plans ouverts au partenaire, lus en lecture seule depuis son portail (addenda 1, Q18; ADR-0178). */
    @Bean
    public LireLesPlansPartages lireLesPlansPartages(DepotPlansPartages depot, PlansPourLesPartenaires plans) {
        return new LireLesPlansPartages(sources, depot, plans);
    }

    /** Les services rendus hors plan, déclarés par les partenaires (critère 8.5, ADR-0081). */
    @Bean
    public ServicesDeclaresParLesPartenaires servicesDeclaresParLesPartenaires(
            DepotServicesDeclares services, RattacherLesServicesDeclares rattacher,
            ParametresDEtablissement parametres, GardeDesModules garde, TransactionUnique transaction) {
        return new ServicesDeclaresParLesPartenaires(sources, services,
                rattachements(rattacher, parametres, garde, transaction));
    }

    /**
     * Critère 8.5 (ADR-0135) : le rattachement suit le réglage de l'établissement, et la décision comme le service rendu
     * s'écrivent dans une seule transaction.
     */
    static ServicesDeclaresParLesPartenaires.Rattachements rattachements(RattacherLesServicesDeclares rattacher,
            ParametresDEtablissement parametres, GardeDesModules garde, TransactionUnique transaction) {
        return new ServicesDeclaresParLesPartenaires.Rattachements(servicesRendus(rattacher),
                etablissement -> rattacher(parametres, garde, etablissement),
                travail -> transaction.executer(() -> {
                    travail.run();
                    return null;
                }));
    }

    /**
     * Le port des partenaires servi par le suivi des services rendus (ADR-0135) : ce module-ci ne requiert pas l'autre,
     * la composition traduit la déclaration reconnue — signée par qui l'a reconnue, à l'instant de la décision.
     */
    static ServicesRendusDesServicesDeclares servicesRendus(RattacherLesServicesDeclares rattacher) {
        return (contexte, mandat, reconnu) -> rattacher.rattacher(contexte, new ServiceDeclareReconnu(
                        reconnu.identifiant(), reconnu.usager(), confie(mandat), reconnu.prestation().rendu(),
                        java.time.Duration.ofMinutes(reconnu.prestation().dureeEnMinutes()),
                        reconnu.decision().orElseThrow().par(), reconnu.decision().orElseThrow().le()))
                .map(cree -> new ServicesRendusDesServicesDeclares.Rattachement(cree.occurrence(), cree.serviceRendu()));
    }

    /**
     * Critère 8.5 (ADR-0135) : un service reconnu devient le service rendu de son occurrence si l'établissement compte
     * les services déclarés comme rendus — le réglage de la facturation, éteint par défaut (ADR-0119).
     */
    static boolean rattacher(ParametresDEtablissement parametres, GardeDesModules garde,
                             IdentifiantEtablissement etablissement) {
        return garde.estActif(ContexteAutorisation.systeme(etablissement), FACTURATION)
                && parametres.enVigueur(etablissement, FACTURATION.valeur())
                .valeur(FaitsAvecLesServicesDeclares.PARAMETRE).map(Boolean::parseBoolean).orElse(false);
    }

    /**
     * Les pièces déposées par les partenaires, en quarantaine (critère 8.4, ADR-0089), après le contrôle antivirus
     * configuré par {@link ConfigurationAntivirus} (ADR-0094).
     */
    @Bean
    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public PiecesDeposeesParLesPartenaires piecesDeposeesParLesPartenaires(DepotPiecesDeposees depots,
                                                                           ControleAntivirus antivirus,
                                                                           DepotPiecesJointes pieces,
                                                                           EntrepotDeDocuments entrepot,
                                                                           ChiffrementDesDonnees chiffrement,
                                                                           ConsulterLesReferentiels referentiels) {
        return new PiecesDeposeesParLesPartenaires(sources, depots, new PiecesDeposeesParLesPartenaires.Reception(
                antivirus, new DossierPourLesPiecesDeposeesParLesPartenaires(
                        new PiecesDuDossierPourLesPartenaires.Stockage(pieces, entrepot, chiffrement), referentiels)));
    }

    /** Invitations par courriel au portail partenaire (critère 8.6, ADR-0059). */
    @Bean
    public InviterLesPartenaires inviterLesPartenaires(DepotEtablissements etablissements, GardeDesModules garde,
                                                       CourrierDesPartenaires courrier,
                                                       DepotInvitationsAuPortail invitations,
                                                       List<SourceDesAvis> sourcesDesAvis) {
        return new InviterLesPartenaires(sources, new InviterLesPartenaires.Envoi(etablissements, portailOffert(garde),
                courrier, invitations), new SourcesDesAvis(sourcesDesAvis));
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

    /** Les ressources qui hébergent un usager, nommées par son milieu de vie (addenda 1, Q15; ADR-0172). */
    @Bean
    public RessourcesDesMilieuxDeVie ressourcesDesMilieuxDeVie(GardeDesModules garde) {
        return new RessourcesDesMilieuxDeVieAuRepertoire(new PartenairesPourLesAutresModules(sources), garde);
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
