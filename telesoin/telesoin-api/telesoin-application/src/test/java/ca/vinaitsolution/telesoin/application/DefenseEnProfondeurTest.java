package ca.vinaitsolution.telesoin.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.dossier.ConsulterDossierUsager;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.TypesDeBeneficiaireDEssai;
import ca.vinaitsolution.telesoin.application.interpretation.GererLeConsentementALAide;
import ca.vinaitsolution.telesoin.application.organisation.PorteeDesEquipes;
import ca.vinaitsolution.telesoin.application.sante.TenirLeProfilMedicamenteux;
import ca.vinaitsolution.telesoin.application.sante.TenirLesAllergies;
import ca.vinaitsolution.telesoin.application.sante.TenirLesConsultations;
import ca.vinaitsolution.telesoin.domain.sante.AllergieOuIntolerance;
import ca.vinaitsolution.telesoin.domain.sante.Consultation;
import ca.vinaitsolution.telesoin.domain.sante.DepotAllergies;
import ca.vinaitsolution.telesoin.domain.sante.DepotConsultations;
import ca.vinaitsolution.telesoin.domain.sante.DepotMedication;
import ca.vinaitsolution.telesoin.domain.sante.LigneDeMedication;
import ca.vinaitsolution.telesoin.domain.sante.StatutAllergie;
import ca.vinaitsolution.telesoin.application.alerte.TraiterAlerte;
import ca.vinaitsolution.telesoin.application.interpretation.InterpreterLeDossier;
import ca.vinaitsolution.telesoin.application.interpretation.RedacteurSousAutorisation;
import ca.vinaitsolution.telesoin.domain.interpretation.DonneesAInterpreter;
import ca.vinaitsolution.telesoin.domain.interpretation.InterpreteClinique;
import ca.vinaitsolution.telesoin.application.protocole.SimulerProtocole;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.application.consentement.GererConsentements;
import ca.vinaitsolution.telesoin.application.sante.TenirLaListeDesProblemes;
import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.SignalementAlerte;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.sante.DepotProblemes;
import ca.vinaitsolution.telesoin.domain.sante.ProblemeDeSante;
import ca.vinaitsolution.telesoin.application.communication.PasserUnAppel;
import ca.vinaitsolution.telesoin.application.doubles.CyclesDeVieDEssai;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.tache.CycleDeVieDesTaches;
import ca.vinaitsolution.telesoin.application.education.GererLeContenuEducatif;
import ca.vinaitsolution.telesoin.application.intervention.DocumenterUneIntervention;
import ca.vinaitsolution.telesoin.application.objetconnecte.ConnecterUnAppareil;
import ca.vinaitsolution.telesoin.application.organisation.GererLOrganisation;
import ca.vinaitsolution.telesoin.application.parc.GererLeParc;
import ca.vinaitsolution.telesoin.application.protocole.PublierProtocole;
import ca.vinaitsolution.telesoin.application.protocole.RedigerProtocole;
import ca.vinaitsolution.telesoin.application.suivi.GererEpisodeSuivi;
import ca.vinaitsolution.telesoin.application.tache.GererLesTaches;
import ca.vinaitsolution.telesoin.domain.communication.DepotAppels;
import ca.vinaitsolution.telesoin.domain.communication.SessionAppel;
import ca.vinaitsolution.telesoin.domain.education.DepotEducation;
import ca.vinaitsolution.telesoin.domain.education.FicheEducative;
import ca.vinaitsolution.telesoin.domain.intervention.DepotInterventions;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.domain.objetconnecte.AppairageAppareil;
import ca.vinaitsolution.telesoin.domain.objetconnecte.CatalogueDesModeles;
import ca.vinaitsolution.telesoin.domain.objetconnecte.DepotObjetsConnectes;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.parc.Appareil;
import ca.vinaitsolution.telesoin.domain.parc.DepotParc;
import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.BrouillonProtocole;
import ca.vinaitsolution.telesoin.domain.protocole.DepotRedactionProtocoles;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.tache.DepotTaches;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.tache.Tache;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * La seconde barrière : ce qui se passe si la première cède.
 *
 * <p>Chaque dépôt filtre déjà sur l'établissement, et chaque cas d'utilisation revérifie ensuite que
 * l'objet chargé appartient bien au locataire de l'appelant. Cette seconde vérification paraît
 * redondante — et c'est exactement pourquoi elle n'était éprouvée par aucun test : les doubles,
 * comme la vraie base, ne rendent jamais rien d'un autre établissement.
 *
 * <p>Une clause {@code WHERE} oubliée dans une requête, une jointure élargie lors d'une
 * optimisation, une migration qui déplace un filtre : il suffit d'une fois. Ces tests substituent
 * donc des dépôts qui <strong>fuient délibérément</strong>, et vérifient que le cas d'utilisation
 * refuse malgré tout. C'est la seule manière de savoir si la seconde barrière tient, plutôt que de
 * l'espérer.
 */
@DisplayName("Défense en profondeur du cloisonnement")
class DefenseEnProfondeurTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI =
            IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneOffset.UTC);

    /** Contexte d'un intervenant de la Capitale-Nationale, doté de tous les rôles utiles. */
    private static ContexteAutorisation capitale() {
        return new ContexteAutorisation("inf.tremblay", CAPITALE, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PARC, Role.ROLE_TS_PILOTAGE,
                        Role.ROLE_TS_INSCRIPTION));
    }

    @Test
    @DisplayName("un appareil d'un autre établissement est refusé, même si le dépôt le rend")
    void appareilEtranger() {
        Appareil etranger = Appareil.entrerEnParc("OX-1", ABITIBI, FamilleAppareil.OXYMETRE,
                "Nonin", MAINTENANT);
        DepotParc quiFuit = new DepotsEnMemoire.Parc() {
            @Override
            public Optional<Appareil> parNumeroDeSerie(ContexteAutorisation contexte,
                                                       String numeroDeSerie) {
                return Optional.of(etranger);
            }
        };
        GererLeParc gerer = new GererLeParc(quiFuit, new DepotsEnMemoire.Episodes(), HORLOGE);

        assertThatThrownBy(() -> gerer.activer(capitale(), "OX-1"))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("une tâche d'un autre établissement est refusée, même si le dépôt la rend")
    void tacheEtrangere() {
        Tache etrangere = Tache.ouvrir(new Tache.Ouverture(USAGER, ABITIBI, "Rappeler",
                MAINTENANT.plus(Duration.ofDays(1)), "inf.abitibi", null, OrigineTache.MANUELLE,
                null, "inf.abitibi"), new CyclesDeVieDEssai().cycles().enVigueur(ABITIBI, CycleDeVieDesTaches.OBJET), MAINTENANT);
        DepotTaches quiFuit = new DepotsEnMemoire.Taches() {
            @Override
            public Optional<Tache> tache(ContexteAutorisation contexte, UUID identifiant) {
                return Optional.of(etrangere);
            }
        };
        GererLesTaches gerer = new GererLesTaches(quiFuit, new DepotsEnMemoire.Episodes(),
                new DepotsEnMemoire.Organisation(), new DepotsEnMemoire.Usagers(),
                new GererLesTaches.Regles(new CyclesDeVieDEssai().cycles(), etablissement -> true,
                        etablissement -> HORLOGE, (contexte, porteur) -> true),
                HORLOGE);

        assertThatThrownBy(() -> gerer.transiter(capitale(),
                etrangere.identifiant().toString(), new GererLesTaches.Passage("DEMARRER", null)))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("un épisode d'un autre établissement est refusé, même si le dépôt le rend")
    void episodeEtranger() {
        EpisodeSuivi etranger = EpisodeSuivi.activer(
                new OuvertureEpisode(USAGER, ABITIBI, "MPOC-STD", 1, null), MAINTENANT,
                "inf.abitibi");
        DepotEpisodesSuivi quiFuit = new DepotsEnMemoire.Episodes() {
            @Override
            public Optional<EpisodeSuivi> episodeOuvertDe(ContexteAutorisation contexte,
                                                          IdentifiantUsager usager) {
                return Optional.of(etranger);
            }
        };
        GererEpisodeSuivi gerer = new GererEpisodeSuivi(quiFuit, HORLOGE);

        assertThatThrownBy(() -> gerer.clore(capitale(), USAGER, EtatSuivi.DECES, null))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("une équipe d'un autre établissement est refusée, même si le dépôt la rend")
    void equipeEtrangere() {
        Equipe etrangere = Equipe.constituer(new IdentifiantEquipe(UUID.randomUUID()), ABITIBI,
                "PS-1", "Équipe Abitibi", Set.of("inf.abitibi"));
        DepotOrganisation quiFuit = new DepotsEnMemoire.Organisation() {
            @Override
            public Optional<Equipe> equipe(ContexteAutorisation contexte,
                                           IdentifiantEquipe identifiant) {
                return Optional.of(etrangere);
            }
        };
        GererLOrganisation gerer = new GererLOrganisation(quiFuit, new ReferentielsDEssai().consultation());

        assertThatThrownBy(() -> gerer.ajouterUnMembre(capitale(),
                etrangere.identifiant().valeur().toString(), "inf.tremblay"))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("un appel d'un autre établissement est refusé, même si le dépôt le rend")
    void appelEtranger() {
        SessionAppel etranger = SessionAppel.ouvrir(new SessionAppel.Ouverture(USAGER, ABITIBI,
                new ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur(UUID.randomUUID()), true, "inf.abitibi", null), MAINTENANT);
        DepotAppels quiFuit = new DepotsEnMemoire.Appels() {
            @Override
            public Optional<SessionAppel> appel(ContexteAutorisation contexte, UUID identifiant) {
                return Optional.of(etranger);
            }
        };
        PasserUnAppel passer = new PasserUnAppel(new PasserUnAppel.Sources(quiFuit,
                PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE), new DepotsEnMemoire.JetonsMedia(),
                new ReferentielsDEssai().consultation()), HORLOGE);

        assertThatThrownBy(() -> passer.terminer(capitale(),
                etranger.identifiant().toString()))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("un appairage d'un autre établissement est refusé, même si le dépôt le rend")
    void appairageEtranger() {
        AppairageAppareil etranger = AppairageAppareil.appairer("OX-1",
                CatalogueDesModeles.parCode("BLE-OXYMETRE-GENERIQUE").orElseThrow(), USAGER,
                ABITIBI, "inf.abitibi", MAINTENANT);
        DepotObjetsConnectes quiFuit = new DepotsEnMemoire.ObjetsConnectes() {
            @Override
            public Optional<AppairageAppareil> appairageActif(ContexteAutorisation contexte,
                                                              String numeroDeSerie) {
                return Optional.of(etranger);
            }
        };
        ConnecterUnAppareil connecter =
                new ConnecterUnAppareil(quiFuit, new DepotsEnMemoire.Episodes(),
                        ca.vinaitsolution.telesoin.application.doubles.ConsentementsParFinaliteDEssai.toutAdmis(), HORLOGE);

        assertThatThrownBy(() -> connecter.clore(capitale(), "OX-1", "Fin de suivi"))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("une note d'un autre établissement est refusée, même si le dépôt la rend")
    void noteEtrangere() {
        NoteIntervention etrangere = NoteIntervention.consigner(USAGER, ABITIBI,
                new ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur(UUID.randomUUID()),
                "Appel", Duration.ofMinutes(5), null,
                "inf.abitibi", MAINTENANT, MAINTENANT);
        DepotInterventions quiFuit = new DepotsEnMemoire.Interventions() {
            @Override
            public Optional<NoteIntervention> note(ContexteAutorisation contexte,
                                                   UUID identifiant) {
                return Optional.of(etrangere);
            }
        };
        DocumenterUneIntervention documenter =
                new DocumenterUneIntervention(new DocumenterUneIntervention.Sources(quiFuit,
                        new DepotsEnMemoire.Episodes(), new ReferentielsDEssai().consultation()),
                        PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE), HORLOGE);

        assertThatThrownBy(() -> documenter.rectifier(capitale(),
                etrangere.identifiant().toString(), new DocumenterUneIntervention.Rectification("Résumé corrigé", "Erreur")))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("une fiche d'un autre établissement ne se remet pas, même si le dépôt la rend")
    void ficheEtrangere() {
        FicheEducative etrangere = new FicheEducative("MPOC-SOUFFLE", 1, ABITIBI, "Gérer",
                "Résumé", "Contenu", "fr-CA", MAINTENANT, "pilote.abitibi");
        DepotEducation quiFuit = new DepotsEnMemoire.Education() {
            @Override
            public Optional<FicheEducative> ficheCourante(ContexteAutorisation contexte,
                                                          String code) {
                return Optional.of(etrangere);
            }
        };
        GererLeContenuEducatif gerer = new GererLeContenuEducatif(quiFuit,
                PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE), HORLOGE);

        assertThatThrownBy(() -> gerer.remettre(capitale(), USAGER, "MPOC-SOUFFLE"))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("un protocole d'un autre établissement est refusé, même si le dépôt le rend")
    void protocoleEtranger() {
        BrouillonProtocole etranger = BrouillonProtocole.creer("MPOC-STD", ABITIBI, "Suivi",
                "pilote.abitibi", MAINTENANT);
        DepotRedactionProtocoles quiFuit = new DepotsEnMemoire.RedactionProtocoles() {
            @Override
            public Optional<BrouillonProtocole> brouillon(ContexteAutorisation contexte,
                                                          String code) {
                return Optional.of(etranger);
            }
        };

        assertThatThrownBy(() -> new RedigerProtocole(quiFuit, HORLOGE)
                .consulter(capitale(), "MPOC-STD"))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> new PublierProtocole(quiFuit, HORLOGE)
                .executer(capitale(), "MPOC-STD"))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("une alerte d'un autre établissement est refusée, même si le dépôt la rend")
    void alerteEtrangere() {
        /*
         * L'alerte est le cas où la fuite coûterait le plus cher : la prendre en charge la retire
         * de la file de l'équipe à qui elle revient. Une alerte critique disparaîtrait ainsi de
         * l'écran de ceux qui devaient y répondre, prise par quelqu'un qui ne suit pas la personne.
         */
        Alerte etrangere = Alerte.generer(new SignalementAlerte(USAGER, ABITIBI, "REGLE-SPO2",
                "saturation basse", NiveauAlerte.CRITIQUE, Parametre.SATURATION_OXYGENE,
                new java.math.BigDecimal("85"), null, 1, UUID.randomUUID(), null), MAINTENANT);
        DepotAlertes quiFuit = new DepotsEnMemoire.Alertes() {
            @Override
            public Optional<Alerte> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
                return Optional.of(etrangere);
            }
        };
        TraiterAlerte traiter = new TraiterAlerte(quiFuit, new DepotsEnMemoire.Organisation(),
                new ReferentielsDEssai().consultation(), HORLOGE);

        assertThatThrownBy(() -> traiter.prendreEnCharge(capitale(), etrangere.identifiant()))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> traiter.consulter(capitale(), etrangere.identifiant()))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("un problème de santé d'un autre établissement est refusé, même si le dépôt le rend")
    void problemeEtranger() {
        ProblemeDeSante etranger = ProblemeDeSante.consigner(
                new ProblemeDeSante.Description(USAGER, ABITIBI, "MPOC", null, MAINTENANT, null),
                "inf.abitibi", MAINTENANT);
        DepotProblemes quiFuit = new DepotsEnMemoire.Problemes() {
            @Override
            public Optional<ProblemeDeSante> parIdentifiant(ContexteAutorisation contexte,
                                                            UUID identifiant) {
                return Optional.of(etranger);
            }
        };
        TenirLaListeDesProblemes problemes = new TenirLaListeDesProblemes(quiFuit,
                PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE), HORLOGE);

        assertThatThrownBy(() -> problemes.resoudre(capitale(),
                new TenirLaListeDesProblemes.Resolution(etranger.identifiant(), MAINTENANT)))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("un consentement d'un autre établissement ne se révoque pas, même si le dépôt le rend")
    void consentementEtranger() {
        /*
         * Révoquer chez le voisin serait retirer à quelqu'un un accès qu'il tient légitimement —
         * une atteinte silencieuse, du côté de la restriction plutôt que de la divulgation, et
         * d'autant plus difficile à diagnostiquer que le proche verrait simplement le dossier se
         * fermer sans explication.
         */
        Consentement etranger = Consentement.accorder(USAGER, ABITIBI,
                new Consentement.Beneficiaire("proche.abitibi", TypesDeBeneficiaireDEssai.PROCHE_AIDANT,
                        PorteeConsentement.consultationSeule()),
                MAINTENANT, "agent.abitibi");
        DepotConsentements quiFuit = new DepotsEnMemoire.Consentements() {
            @Override
            public Optional<Consentement> parIdentifiant(ContexteAutorisation contexte,
                                                         UUID identifiant) {
                return Optional.of(etranger);
            }
        };

        assertThatThrownBy(() -> new GererConsentements(quiFuit, new ReferentielsDEssai().consultation(),
                ca.vinaitsolution.telesoin.application.doubles.ConsentementsParFinaliteDEssai.toutAdmis(), HORLOGE)
                .revoquer(capitale(), etranger.identifiant(), "motif"))
                .isInstanceOf(AccesRefuse.class);
    }

    /**
     * Un épisode ouvert dans un autre établissement, rendu par un dépôt qui fuit.
     *
     * <p>C'est la fuite la plus lourde de conséquences : l'épisode est la porte d'entrée du dossier
     * de télésuivi. Quatre cas d'utilisation le chargent puis vérifient son établissement, et une
     * jointure élargie les ouvrirait tous les quatre d'un coup.
     */
    /**
     * Rédacteur à règles (aucun registre consulté) qui échoue s'il est appelé : la lecture doit être
     * refusée avant que quoi que ce soit lui soit remis.
     */
    private static final class ReglesQuiNeDoiventPasServir implements InterpreteClinique {
        @Override
        public SyntheseClinique.Redaction rediger(DonneesAInterpreter donnees) {
            throw new AssertionError("le dossier d'un autre établissement a été remis au rédacteur");
        }

        @Override
        public String signature() {
            return "règles d'essai";
        }

        @Override
        public boolean transmetHorsDuParc() {
            return false;
        }

        @Override
        public boolean estFondeSurUnModele() {
            return false;
        }
    }

    private DepotEpisodesSuivi episodesQuiFuient() {
        EpisodeSuivi etranger = EpisodeSuivi.activer(
                new OuvertureEpisode(USAGER, ABITIBI, "MPOC-STD", 1, null),
                MAINTENANT.minus(Duration.ofDays(10)), "pilote.abitibi");
        return new DepotsEnMemoire.Episodes() {
            @Override
            public Optional<EpisodeSuivi> episodeOuvertDe(ContexteAutorisation contexte,
                                                          IdentifiantUsager usager) {
                return Optional.of(etranger);
            }
        };
    }

    @Test
    @DisplayName("le dossier de télésuivi d'un autre établissement est refusé, même si le dépôt le rend")
    void dossierEtranger() {
        ConsulterDossierUsager consulter = new ConsulterDossierUsager(episodesQuiFuient(),
                new ConsulterDossierUsager.Lectures(new DepotsEnMemoire.Mesures(),
                        new DepotsEnMemoire.MesuresAttendues(), new DepotsEnMemoire.Alertes(),
                        new DepotsEnMemoire.Protocoles()),
                new PorteeDesEquipes(new DepotsEnMemoire.Organisation()), HORLOGE);

        assertThatThrownBy(() -> consulter.executer(capitale(), USAGER))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("le consentement à l'aide d'un autre établissement ne se décide pas d'ici")
    void consentementALAideEtranger() {
        GererLeConsentementALAide gerer = new GererLeConsentementALAide(
                new DepotsEnMemoire.ConsentementsDAide(), episodesQuiFuient(), null, HORLOGE);

        assertThatThrownBy(() -> gerer.decider(capitale(),
                new GererLeConsentementALAide.Commande(USAGER, true, false, null)))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("une allergie d'un autre établissement ne se révise pas, même si le dépôt la rend")
    void allergieEtrangere() {
        ReferentielsDEssai referentiels = new ReferentielsDEssai();
        var severe = referentiels.lue(ABITIBI, AllergieOuIntolerance.REFERENTIEL_DE_LA_CRITICITE, "SEVERE");
        AllergieOuIntolerance etrangere = AllergieOuIntolerance.consigner(
                new AllergieOuIntolerance.Declaration(USAGER, ABITIBI, "pénicilline",
                        referentiels.lue(ABITIBI, AllergieOuIntolerance.REFERENTIEL_DE_LA_CATEGORIE, "MEDICAMENT").id(),
                        severe.id(), "urticaire"),
                severe, "inf.abitibi", MAINTENANT);
        DepotAllergies quiFuit = new DepotsEnMemoire.Allergies() {
            @Override
            public Optional<AllergieOuIntolerance> parIdentifiant(ContexteAutorisation contexte,
                                                                  UUID identifiant) {
                return Optional.of(etrangere);
            }
        };

        assertThatThrownBy(() -> new TenirLesAllergies(quiFuit,
                PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE), referentiels.consultation(), HORLOGE)
                .reviser(capitale(), new TenirLesAllergies.Revision(etrangere.identifiant(),
                        StatutAllergie.INFIRMEE, referentiels.criticite(ABITIBI, "LEGERE"), null, "revue")))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("une ligne de médication d'un autre établissement ne s'arrête pas d'ici")
    void medicationEtrangere() {
        /*
         * Arrêter un traitement chez le voisin est le geste le plus dangereux de cette liste : il
         * ne divulgue rien, il retire. Personne ne s'en apercevrait avant que l'usager cesse de
         * recevoir ce qu'on lui prescrivait.
         */
        var prescription = new ReferentielsDEssai().lue(ABITIBI, LigneDeMedication.REFERENTIEL_DE_LA_SOURCE,
                "PRESCRIPTION");
        LigneDeMedication etrangere = LigneDeMedication.consigner(
                new LigneDeMedication.Prescription(USAGER, ABITIBI, null, "Salbutamol",
                        "2 inhalations", new ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur(UUID.randomUUID()),
                        prescription.id(), "dr.abitibi", MAINTENANT),
                prescription, new LigneDeMedication.Consignation("inf.abitibi", MAINTENANT, null));
        DepotMedication quiFuit = new DepotsEnMemoire.Medication() {
            @Override
            public Optional<LigneDeMedication> parIdentifiant(ContexteAutorisation contexte,
                                                              UUID identifiant) {
                return Optional.of(etrangere);
            }
        };

        assertThatThrownBy(() -> new TenirLeProfilMedicamenteux(new TenirLeProfilMedicamenteux.Sources(quiFuit,
                new DepotsEnMemoire.Allergies(), new DepotsEnMemoire.Produits(),
                PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE), new ReferentielsDEssai().consultation()), HORLOGE)
                .arreter(capitale(), new TenirLeProfilMedicamenteux.Arret(etrangere.identifiant(),
                        MAINTENANT, "fin de traitement")))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("une consultation d'un autre établissement ne se clôt pas, même si le dépôt la rend")
    void consultationEtrangere() {
        Consultation etrangere = Consultation.consigner(new Consultation.Ouverture(USAGER, ABITIBI,
                new ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur(UUID.randomUUID()), "toux",
                MAINTENANT.minus(Duration.ofHours(1)),
                "inf.abitibi", null, null, null), MAINTENANT);
        DepotConsultations quiFuit = new DepotsEnMemoire.Consultations() {
            @Override
            public Optional<Consultation> parIdentifiant(ContexteAutorisation contexte,
                                                         UUID identifiant) {
                return Optional.of(etrangere);
            }
        };

        assertThatThrownBy(() -> new TenirLesConsultations(new TenirLesConsultations.Sources(quiFuit,
                new DepotsEnMemoire.Problemes(), new DepotsEnMemoire.Medication(), new DepotsEnMemoire.Allergies(),
                PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE), new ReferentielsDEssai().consultation()), HORLOGE)
                .clore(capitale(), new TenirLesConsultations.Cloture(etrangere.identifiant(),
                        "constat", null, "suite")))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("un protocole d'un autre établissement ne se simule pas, même si le dépôt le rend")
    void simulationEtrangere() {
        /*
         * La simulation rejoue un protocole sur des mesures réelles pour montrer ce qu'il aurait
         * déclenché. Sur le protocole d'un autre établissement, elle divulguerait à la fois ses
         * règles d'alerte — son savoir-faire clinique — et le comportement des dossiers qu'il
         * suit.
         */
        BrouillonProtocole etranger = BrouillonProtocole.creer("MPOC-ABI", ABITIBI, "Suivi",
                "pilote.abitibi", MAINTENANT);
        DepotRedactionProtocoles quiFuit = new DepotsEnMemoire.RedactionProtocoles() {
            @Override
            public Optional<BrouillonProtocole> brouillon(ContexteAutorisation contexte,
                                                          String code) {
                return Optional.of(etranger);
            }
        };

        assertThatThrownBy(() -> new SimulerProtocole(quiFuit, new DepotsEnMemoire.Episodes(),
                new DepotsEnMemoire.Mesures(), new DepotsEnMemoire.Protocoles(), HORLOGE)
                .executer(capitale(), "MPOC-ABI", Duration.ofDays(7)))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("une lecture assistée ne se produit pas sur l'épisode d'un autre établissement")
    void interpretationEtrangere() {
        /*
         * Le geste le plus coûteux de tous : il assemble les mesures, les réponses, les alertes et
         * le dossier de santé d'une personne, et les remet à un rédacteur. Sur le dossier du
         * voisin, c'est une divulgation complète, sortie du périmètre en une seule requête.
         */
        InterpreterLeDossier interpreter = new InterpreterLeDossier(
                new InterpreterLeDossier.Depots(episodesQuiFuient(), new DepotsEnMemoire.Mesures(),
                        new DepotsEnMemoire.MesuresAttendues(),
                        new DepotsEnMemoire.Questionnaires(), new DepotsEnMemoire.Alertes(),
                        new DepotsEnMemoire.Protocoles(), new DepotsEnMemoire.Usagers(),
                        PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE)),
                new DepotsEnMemoire.Syntheses(), new DepotsEnMemoire.ConsentementsDAide(),
                null, new RedacteurSousAutorisation(new ReglesQuiNeDoiventPasServir(), null, etablissement -> HORLOGE),
                etablissement -> HORLOGE);

        assertThatThrownBy(() -> interpreter.executer(capitale(),
                new InterpreterLeDossier.Commande(USAGER,
                        SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, 14)))
                .isInstanceOf(AccesRefuse.class);
    }
}
