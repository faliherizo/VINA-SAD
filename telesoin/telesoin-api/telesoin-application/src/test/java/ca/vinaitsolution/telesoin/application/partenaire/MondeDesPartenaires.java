package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.application.doubles.ConsentementsParFinaliteDEssai;
import ca.vinaitsolution.telesoin.application.doubles.DemandesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PartenairesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.partenaire.CommandesDuRepertoire.CommandeEntente;
import ca.vinaitsolution.telesoin.application.partenaire.CommandesDuRepertoire.CommandeFiche;
import ca.vinaitsolution.telesoin.application.partenaire.CommandesDuRepertoire.CommandeResponsable;
import ca.vinaitsolution.telesoin.domain.consentement.ConsentementsParFinalite;
import ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement;
import ca.vinaitsolution.telesoin.domain.cyclevie.PositionDansLeCycle;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.Destinataire;
import ca.vinaitsolution.telesoin.domain.demande.NatureDeDemande;
import ca.vinaitsolution.telesoin.domain.demande.OrientationDeDemande;
import ca.vinaitsolution.telesoin.domain.demande.ReferentielsDesDemandes;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partenaire.ReferentielsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Un établissement d'essai pour les cas d'utilisation des partenaires (ADR-0047), partagé par les essais
 * d'application et les scénarios BDD : deux équipes, deux territoires (dont un désactivé), deux usagers — Louise,
 * qui admet le partage avec les partenaires, et Marc, qui l'a refusé —, les référentiels de production et des
 * dépôts en mémoire. Les contextes reprennent les permissions des modèles de rôles (ConfigurationRoles).
 */
public final class MondeDesPartenaires {

    public static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    public static final IdentifiantEtablissement VOISIN = IdentifiantEtablissement.abitibiTemiscamingue();
    public static final Instant MAINTENANT = Instant.parse("2027-03-10T15:00:00Z");
    public static final LocalDate AUJOURDHUI = LocalDate.of(2027, 3, 10);
    public static final IdentifiantEquipe NORD = new IdentifiantEquipe(new UUID(7, 1));
    public static final IdentifiantEquipe SUD = new IdentifiantEquipe(new UUID(7, 2));
    public static final String JULIE = "eesad.julie";

    static final List<String> INTERNES = List.of("partenaires.repertoire.consulter", "partenaires.mandats.consulter",
            "partenaires.mandats.gerer");
    static final List<String> PORTAIL = List.of("partenaires.portail.utiliser",
            "services-rendus.services.confirmer-pour-un-partenaire");

    public final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    public final PartenairesEnMemoire.Partenaires partenaires = new PartenairesEnMemoire.Partenaires();
    public final PartenairesEnMemoire.Mandats mandats = new PartenairesEnMemoire.Mandats();
    public final DemandesEnMemoire.Demandes demandes = new DemandesEnMemoire.Demandes();
    public final DemandesEnMemoire.Orientations orientations = new DemandesEnMemoire.Orientations();
    public final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    public final DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
    public final DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes();
    public final IdentifiantUsager louise;
    public final IdentifiantUsager marc;
    public final GererLeRepertoireDesPartenaires repertoire;
    public final SuivreLesMandatsDesPartenaires suivi;
    public final PortailDuPartenaire portail;
    public final PartenairesPourLesAutresModules ports;
    public final SourcesDesPartenaires sources;
    /** Le consentement au partage en vigueur : Marc l'a refusé; un essai peut le changer. */
    public ConsentementsParFinalite consentementsEnVigueur;
    private Instant maintenant = MAINTENANT;
    private final AtomicLong compteur = new AtomicLong();

    public MondeDesPartenaires() {
        organisation.enregistrerEquipe(Equipe.constituer(NORD, ICI, "CLSC-NORD", "Soutien à domicile Nord",
                Set.of("inf.gagnon")));
        organisation.enregistrerEquipe(Equipe.constituer(SUD, ICI, "CLSC-SUD", "Soutien à domicile Sud",
                Set.of("inf.cote")));
        organisation.enregistrerTerritoire(new Territoire("GASPE", ICI, "RLS de La Côte-de-Gaspé"));
        organisation.enregistrerTerritoire(new Territoire("ROCHER", ICI, "RLS du Rocher-Percé").desactive());
        louise = inscrire("TREL48031212", "Tremblay", "Louise");
        marc = inscrire("LAVJ50010111", "Lavoie", "Marc");
        consentementsEnVigueur = ConsentementsParFinaliteDEssai.refuse(TraitementSoumisAuConsentement.PARTENAIRES, marc);
        CalendrierDesEtablissements calendrier = etablissement -> Clock.fixed(maintenant, ZoneOffset.UTC);
        sources = new SourcesDesPartenaires(partenaires, mandats,
                new SourcesDesPartenaires.Ailleurs(demandes, orientations, usagers, organisation, comptes,
                        (etablissement, usager, traitement) -> consentementsEnVigueur.verifier(etablissement, usager,
                                traitement)),
                referentiels.consultation(), calendrier, () -> new UUID(0xAB, compteur.incrementAndGet()));
        repertoire = new GererLeRepertoireDesPartenaires(sources);
        suivi = new SuivreLesMandatsDesPartenaires(sources);
        portail = new PortailDuPartenaire(sources);
        ports = new PartenairesPourLesAutresModules(sources);
    }

    private IdentifiantUsager inscrire(String nam, String nom, String prenom) {
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie(nam), nom, prenom,
                LocalDate.of(1948, 3, 12), "418-555-0100", null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "agent");
        usagers.enregistrer(usager);
        return usager.identifiant();
    }

    /** Avance l'horloge de l'établissement. */
    public void avancer(java.time.Duration duree) {
        maintenant = maintenant.plus(duree);
    }

    public Instant maintenant() {
        return maintenant;
    }

    public static ContexteAutorisation pilote() {
        return new ContexteAutorisation("pilote", ICI, Set.of(), Set.of(Role.ROLE_TS_PILOTAGE), Set.copyOf(
                java.util.stream.Stream.concat(INTERNES.stream(), java.util.stream.Stream.of("partenaires.repertoire.gerer"))
                        .toList()));
    }

    /** L'infirmière Gagnon, de l'équipe Nord, aux permissions de l'intervenant. */
    public static ContexteAutorisation intervenante() {
        return new ContexteAutorisation("inf.gagnon", ICI, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT),
                Set.copyOf(INTERNES));
    }

    /** L'infirmière Côté, de l'équipe Sud, à un rôle personnalisé limité à ses équipes. */
    public static ContexteAutorisation coteEnEquipe() {
        return new ContexteAutorisation("inf.cote", ICI, Set.of(), Set.of(), Set.copyOf(INTERNES))
                .avecPortee(Set.copyOf(INTERNES));
    }

    public static ContexteAutorisation administration() {
        return new ContexteAutorisation("admin", ICI, Set.of(), Set.of(Role.ROLE_TS_ADMINISTRATION),
                Set.of("partenaires.repertoire.consulter", "partenaires.repertoire.gerer", "partenaires.comptes.rattacher"));
    }

    public static ContexteAutorisation duPartenaire(String compte) {
        return new ContexteAutorisation(compte, ICI, Set.of(), Set.of(Role.ROLE_TS_PARTENAIRE), Set.copyOf(PORTAIL));
    }

    public UUID valeur(String type, String code) {
        return referentiels.valeur(ICI, type, code);
    }

    public UUID service(String code) {
        return valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, code);
    }

    public CommandeFiche fiche(String nom, String type, String statut, String motif) {
        return new CommandeFiche(nom, valeur(ReferentielsDesPartenaires.TYPE, type), "12, rue de la Mer, Gaspé",
                "418-555-0101", "accueil@eesad.ca", List.of("GASPE"),
                List.of(service("AIDE_A_DOMICILE"), service("SOINS_INFIRMIERS")), 2,
                List.of(new CommandeResponsable("Julie Cyr", "Directrice", "418-555-0102", null)), statut, motif);
    }

    /** Inscrit un partenaire actif de ce type, avec une entente en vigueur sur l'aide à domicile. */
    public UUID partenaireAvecEntente(String nom, String type) {
        UUID partenaire = UUID.fromString(repertoire.inscrire(pilote(), fiche(nom, type, null, null))
                .partenaire().identifiant());
        repertoire.inscrireUneEntente(pilote(), partenaire.toString(), new CommandeEntente("C-2027-01",
                List.of(service("AIDE_A_DOMICILE")), AUJOURDHUI.minusDays(30), AUJOURDHUI.plusDays(20)));
        return partenaire;
    }

    /** Ouvre un compte au rôle partenaire et le rattache au partenaire. */
    public void rattacher(UUID partenaire, String compte) {
        comptes.avec(compte(compte, ICI, Role.ROLE_TS_PARTENAIRE));
        repertoire.rattacher(administration(), partenaire.toString(), compte);
    }

    public static CompteUtilisateur compte(String identifiant, IdentifiantEtablissement etablissement, Role role) {
        return CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, etablissement, identifiant,
                Set.of(role), "empreinte", false), MAINTENANT);
    }

    /** Une demande d'aide à domicile de cet usager, portée par l'équipe Nord, avec cette échéance. */
    public DemandeDeService demande(IdentifiantUsager usager, Instant echeance) {
        DemandeDeService demande = DemandeDeService.reconstituer(new DemandeDeService.Reception(
                        new UUID(0xDE, compteur.incrementAndGet()), usager, ICI,
                        new DemandeDeService.Rattachements(new IdentifiantValeur(service("AIDE_A_DOMICILE")), null, null,
                                new IdentifiantValeur(valeur(ReferentielsDesDemandes.PROVENANCE, "USAGER_OU_PROCHE"))),
                        new DemandeDeService.Priorisation(new IdentifiantValeur(valeur(ReferentielsDesDemandes.PRIORITE,
                                "REGULIERE")), echeance), "Aide au bain deux fois par semaine", null, NORD,
                        MAINTENANT.minusSeconds(86_400)),
                new DemandeDeService.EtatPersiste(new DemandeDeService.Priorisation(new IdentifiantValeur(
                        valeur(ReferentielsDesDemandes.PRIORITE, "REGULIERE")), echeance), NORD, null, null,
                        NatureDeDemande.NOUVELLE, new PositionDansLeCycle("RECUE", 1), null));
        demandes.enregistrer(demande);
        return demande;
    }

    /** Oriente la demande vers le partenaire, comme le ferait l'équipe Nord. */
    public OrientationDeDemande orienter(DemandeDeService demande, UUID partenaire) {
        OrientationDeDemande orientation = OrientationDeDemande.proposer(new UUID(0x0E, compteur.incrementAndGet()),
                demande, new Destinataire.Partenaire(partenaire), "Aide au bain par l'EÉSAD",
                new OrientationDeDemande.Proposition("inf.gagnon", maintenant));
        orientations.proposer(orientation);
        return orientation;
    }
}
