package ca.vinaitsolution.telesoin.application.interpretation;

import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.CyclesDeVieDEssai;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.TypesDeBeneficiaireDEssai;
import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.SignalementAlerte;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.interpretation.ConsentementALAideAutomatisee;
import ca.vinaitsolution.telesoin.domain.interpretation.DepotSyntheses;
import java.util.Optional;
import ca.vinaitsolution.telesoin.domain.interpretation.DonneesAInterpreter;
import ca.vinaitsolution.telesoin.domain.interpretation.InterpretationIndisponible;
import ca.vinaitsolution.telesoin.domain.interpretation.InterpreteClinique;
import ca.vinaitsolution.telesoin.domain.interpretation.NiveauDePreoccupation;
import ca.vinaitsolution.telesoin.domain.interpretation.Observation;
import ca.vinaitsolution.telesoin.domain.interpretation.PisteClinique;
import ca.vinaitsolution.telesoin.domain.interpretation.Recommandation;
import ca.vinaitsolution.telesoin.domain.interpretation.RevueProfessionnelle;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIa;
import ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIaRequise;
import ca.vinaitsolution.telesoin.domain.plateforme.CategorieDeRenseignements;
import ca.vinaitsolution.telesoin.domain.plateforme.EcritDeLOrganisme;
import ca.vinaitsolution.telesoin.domain.plateforme.NatureDeLaDecisionIa;
import ca.vinaitsolution.telesoin.domain.plateforme.PeriodeDeValidite;
import ca.vinaitsolution.telesoin.domain.plateforme.RubriquesDeLAutorisationIa;
import ca.vinaitsolution.telesoin.domain.plateforme.TermesDeLAutorisationIa;
import ca.vinaitsolution.telesoin.domain.plateforme.TraceDeSaisie;
import ca.vinaitsolution.telesoin.domain.plateforme.DecisionDeLOrganisme;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotAutorisationsIa;
import ca.vinaitsolution.telesoin.domain.plateforme.RegistreDesAutorisationsIa;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.JeuDeSeuils;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import ca.vinaitsolution.telesoin.domain.mesure.EtatPersisteOccurrence;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.mesure.PlanificationMesure;
import ca.vinaitsolution.telesoin.domain.mesure.StatutMesureAttendue;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Aide à l'interprétation, côté cas d'utilisation.
 *
 * <p>Ce qui est éprouvé ici est ce que le domaine seul ne peut pas garantir : <strong>ce qui est
 * transmis au rédacteur</strong>, et <strong>qui a le droit de déclencher quoi</strong>. Le rédacteur
 * est un double qui conserve ce qu'il a reçu — c'est la seule façon d'affirmer, par un essai plutôt
 * que par une relecture, qu'aucun nom ni numéro d'assurance maladie ne sort du système.
 */
@DisplayName("Aide à l'interprétation — cas d'utilisation")
class AideALInterpretationTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI =
            IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");
    private static final NumeroAssuranceMaladie NAM = new NumeroAssuranceMaladie("TREL48531216");

    private DepotsEnMemoire.Mesures mesures;
    private DepotsEnMemoire.MesuresAttendues attendues;
    private DepotsEnMemoire.Alertes alertes;
    private DepotsEnMemoire.Episodes episodes;
    private DepotsEnMemoire.Protocoles protocoles;
    private DepotsEnMemoire.Consentements consentements;
    private DepotsEnMemoire.Questionnaires questionnaires;
    private DepotsEnMemoire.Usagers usagers;
    private DepotsEnMemoire.Syntheses syntheses;
    private DepotsEnMemoire.ConsentementsDAide consentementsDAide;
    private DepotsEnMemoire.Taches taches;
    private DepotsEnMemoire.Problemes problemes;
    private DepotsEnMemoire.Allergies allergies;
    private DepotsEnMemoire.Medication medication;
    private RedacteurEspion redacteur;

    private final Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);

    /** Rédacteur d'essai : il conserve ce qu'il a reçu, et rend ce qu'on lui a dit de rendre. */
    private static final class RedacteurEspion implements InterpreteClinique {

        private DonneesAInterpreter recu;
        private boolean transmetHorsDuParc;
        private boolean fondeSurUnModele;
        private RuntimeException panne;
        private SyntheseClinique.Redaction reponse = new SyntheseClinique.Redaction(
                NiveauDePreoccupation.A_EVALUER, "Trois désaturations en quarante-huit heures.",
                "Vos mesures des derniers jours ont été relues par votre équipe de soins.",
                List.of(new Observation("Saturation en oxygène", "trois relevés sous le plancher",
                        "88 %, 89 %, 88 % les 13, 14 et 15 novembre")),
                List.of(new PisteClinique("Exacerbation possible", "désaturation répétée",
                        PisteClinique.Certitude.MODEREE, List.of("auscultation"))),
                List.of(new Recommandation("Joindre l'usagère", Duration.ofHours(4),
                        "désaturation répétée")),
                "rédacteur d'essai");

        @Override
        public SyntheseClinique.Redaction rediger(DonneesAInterpreter donnees) {
            this.recu = donnees;
            if (panne != null) {
                throw panne;
            }
            return reponse;
        }

        @Override
        public String signature() {
            return "rédacteur d'essai";
        }

        @Override
        public boolean transmetHorsDuParc() {
            return transmetHorsDuParc;
        }

        @Override
        public boolean estFondeSurUnModele() {
            return fondeSurUnModele;
        }
    }

    /** Registre des autorisations d'IA de l'établissement, tel que le dépôt le rendrait (lecture seule ici). */
    private RegistreDesAutorisationsIa registreIa = RegistreDesAutorisationsIa.vide(CAPITALE);

    private final DepotAutorisationsIa autorisationsIa = new DepotAutorisationsIa() {
        @Override
        public RegistreDesAutorisationsIa de(IdentifiantEtablissement etablissement) {
            return etablissement.equals(registreIa.etablissement())
                    ? registreIa : RegistreDesAutorisationsIa.vide(etablissement);
        }

        @Override
        public void inscrire(IdentifiantEtablissement etablissement, AutorisationIa autorisation) {
            throw new UnsupportedOperationException("l'aide à l'interprétation n'inscrit rien au registre");
        }

        @Override
        public void ajouterDecision(UUID autorisation, DecisionDeLOrganisme decision) {
            throw new UnsupportedOperationException("l'aide à l'interprétation ne décide rien au registre");
        }
    };

    private RedacteurSousAutorisation sousAutorisation() {
        return new RedacteurSousAutorisation(redacteur, autorisationsIa, etablissement -> horloge);
    }

    @BeforeEach
    void preparer() {
        mesures = new DepotsEnMemoire.Mesures();
        attendues = new DepotsEnMemoire.MesuresAttendues();
        alertes = new DepotsEnMemoire.Alertes();
        episodes = new DepotsEnMemoire.Episodes();
        protocoles = new DepotsEnMemoire.Protocoles();
        consentements = new DepotsEnMemoire.Consentements();
        questionnaires = new DepotsEnMemoire.Questionnaires();
        usagers = new DepotsEnMemoire.Usagers();
        syntheses = new DepotsEnMemoire.Syntheses();
        consentementsDAide = new DepotsEnMemoire.ConsentementsDAide();
        taches = new DepotsEnMemoire.Taches();
        problemes = new DepotsEnMemoire.Problemes();
        allergies = new DepotsEnMemoire.Allergies();
        medication = new DepotsEnMemoire.Medication();
        redacteur = new RedacteurEspion();
    }

    private ContexteAutorisation contexte(String utilisateur, IdentifiantEtablissement etablissement,
                                          Role... roles) {
        Set<Role> ensemble = roles.length == 0 ? EnumSet.noneOf(Role.class)
                : EnumSet.copyOf(List.of(roles));
        return new ContexteAutorisation(utilisateur, etablissement, Set.of(), ensemble);
    }

    private ContexteAutorisation infirmiere() {
        return contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT);
    }

    private InterpreterLeDossier interpreter() {
        return interpreter(etablissement -> horloge);
    }

    private InterpreterLeDossier interpreter(CalendrierDesEtablissements calendrier) {
        return new InterpreterLeDossier(new InterpreterLeDossier.Depots(episodes, mesures, attendues,
                questionnaires, alertes, protocoles, usagers, PorteesDEssai.duDossier(consentements, horloge)),
                syntheses,
                consentementsDAide,
                new ca.vinaitsolution.telesoin.application.sante.ResumerLeDossierDeSante(problemes,
                        allergies, medication,
                        new ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai().consultation()),
                new RedacteurSousAutorisation(redacteur, autorisationsIa, calendrier), calendrier);
    }

    private ConsulterLesSyntheses consulter() {
        return new ConsulterLesSyntheses(syntheses, PorteesDEssai.duDossier(consentements, horloge), horloge);
    }

    private void dossierGarni() {
        episodes.enregistrer(EpisodeSuivi.activer(
                new OuvertureEpisode(USAGER, CAPITALE, "MPOC-STANDARD", 1, null),
                MAINTENANT.minus(Duration.ofDays(30)), "pilote.clinique"));
        protocoles.enregistrerSeuils(JeuDeSeuils.initial(USAGER,
                MAINTENANT.minus(Duration.ofDays(30)), "pilote.clinique",
                Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92))));

        for (int jour = 1; jour <= 3; jour++) {
            Instant priseA = MAINTENANT.minus(Duration.ofDays(jour));
            mesures.enregistrer(Mesure.automatique(USAGER, CAPITALE, Parametre.SATURATION_OXYGENE,
                    new BigDecimal("88"), priseA, priseA.plusSeconds(30), "OXY-001"));
        }

        VersionQuestionnaire version = new VersionQuestionnaire("MPOC-HEBDO", 1,
                "Suivi hebdomadaire MPOC",
                List.of(new Question("q_dyspnee", "Êtes-vous essoufflée au repos ?", null,
                        TypeQuestion.OUI_NON, List.of(), true, null)),
                MAINTENANT.minus(Duration.ofDays(60)));
        questionnaires.versions.add(version);
        questionnaires.enregistrerReponse(new ReponseQuestionnaire(UUID.randomUUID(), USAGER,
                CAPITALE, "MPOC-HEBDO", 1, MAINTENANT.minus(Duration.ofHours(2)),
                USAGER.toString(), ModeCollecte.SAISIE_USAGER, Map.of("q_dyspnee", "oui")));

        alertes.enregistrer(Alerte.generer(new SignalementAlerte(USAGER, CAPITALE, "SPO2-BAS",
                "Saturation sous le plancher", NiveauAlerte.URGENTE, Parametre.SATURATION_OXYGENE,
                new BigDecimal("88"), Seuil.auMoins(92), 1, UUID.randomUUID(), null),
                MAINTENANT.minus(Duration.ofDays(1))));

        usagers.enregistrer(Usager.reconstituer(USAGER, CAPITALE,
                new Usager.Identite(NAM, "Tremblay", "Louise", LocalDate.of(1948, 3, 12),
                        "418-555-0148", null),
                SourceUsager.DOSSIER_CLINIQUE, MAINTENANT.minus(Duration.ofDays(40)),
                "agent.inscription", null));

        consentir(true, true);
    }

    private void consentir(boolean accorde, boolean redacteurDistant) {
        consentementsDAide.enregistrer(new ConsentementALAideAutomatisee(USAGER, CAPITALE, accorde,
                redacteurDistant, MAINTENANT.minus(Duration.ofDays(20)), "inf.tremblay", null));
    }

    /**
     * Le strict nécessaire pour qu'une lecture puisse être produite : un épisode ouvert, des seuils,
     * un consentement — et rien d'observé.
     *
     * <p>Distinct de {@link #dossierGarni()}, qui installe déjà trois mesures et une alerte. Vérifier
     * un tri suppose de choisir soi-même ce qu'on y met, et dans quel ordre.
     */
    private void dossierMinimal() {
        episodes.enregistrer(EpisodeSuivi.activer(
                new OuvertureEpisode(USAGER, CAPITALE, "MPOC-STANDARD", 1, null),
                MAINTENANT.minus(Duration.ofDays(30)), "pilote.clinique"));
        protocoles.enregistrerSeuils(JeuDeSeuils.initial(USAGER,
                MAINTENANT.minus(Duration.ofDays(30)), "pilote.clinique",
                Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92))));
        consentir(true, true);
    }

    private void mesure(BigDecimal valeur, Instant priseA) {
        mesures.enregistrer(Mesure.automatique(USAGER, CAPITALE, Parametre.SATURATION_OXYGENE,
                valeur, priseA, priseA.plusSeconds(30), "OXY-001"));
    }

    private void alerte(NiveauAlerte niveau, Instant genereeA) {
        alertes.enregistrer(Alerte.generer(new SignalementAlerte(USAGER, CAPITALE, "SPO2-BAS",
                "Saturation sous le plancher", niveau, Parametre.SATURATION_OXYGENE,
                new BigDecimal("88"), Seuil.auMoins(92), 1, UUID.randomUUID(), null), genereeA));
    }

    private void occurrence(StatutMesureAttendue statut, Instant echeance) {
        attendues.enregistrer(MesureAttendue.reconstituer(UUID.randomUUID(),
                new PlanificationMesure(USAGER, CAPITALE, Parametre.SATURATION_OXYGENE, echeance,
                        Duration.ofHours(4), 1),
                new EtatPersisteOccurrence(statut, null, null, null)));
    }

    private SyntheseClinique produire() {
        return interpreter().executer(infirmiere(),
                new InterpreterLeDossier.Commande(USAGER,
                        SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, 14));
    }

    @Nested
    @DisplayName("Ce qui est transmis au rédacteur")
    class CeQuiEstTransmis {

        @Test
        @DisplayName("ne contient ni nom, ni numéro d'assurance maladie, ni identifiant technique")
        void aucunIdentifiantDirect() {
            dossierGarni();
            produire();

            String expose = redacteur.recu.exposeSansIdentifiantDirect();
            assertThat(expose)
                    .doesNotContain("Tremblay")
                    .doesNotContain("Louise")
                    .doesNotContain(NAM.valeur())
                    .doesNotContain(USAGER.toString())
                    .doesNotContain("418-555-0148")
                    .doesNotContain("1948");
        }

        @Test
        @DisplayName("porte l'âge et le sexe, qui changent la lecture d'une valeur physiologique")
        void ageEtSexe() {
            dossierGarni();
            produire();

            assertThat(redacteur.recu.profil().ageAnnees()).isEqualTo(79);
            assertThat(redacteur.recu.profil().sexe()).isEqualTo("féminin");
        }

        @Test
        @DisplayName("compte l'âge au jour civil de l'établissement : à 23 h 30 à Montréal, la veille de l'anniversaire")
        void ageAuJourDeLEtablissement() {
            /*
             * Le 16 novembre à 4 h 30 UTC, il est 23 h 30 le 15 à Montréal : l'usagère, née un
             * 16 novembre, n'a pas encore 79 ans là où on la soigne. Compté en UTC, son âge
             * changeait dès 19 h la veille.
             */
            dossierGarni();
            Usager fiche = usagers.contenu.getFirst();
            usagers.enregistrer(Usager.reconstituer(USAGER, CAPITALE,
                    new Usager.Identite(NAM, "Tremblay", "Louise", LocalDate.of(1948, 11, 16),
                            "418-555-0148", null),
                    fiche.source(), fiche.creeA(), fiche.creePar(), null));
            Clock soirAMontreal = Clock.fixed(Instant.parse("2027-11-16T04:30:00Z"),
                    ZoneId.of("America/Toronto"));

            interpreter(etablissement -> soirAMontreal).executer(infirmiere(),
                    new InterpreterLeDossier.Commande(USAGER,
                            SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, 14));

            assertThat(redacteur.recu.profil().ageAnnees()).isEqualTo(78);
        }

        @Test
        @DisplayName("supporte un usager absent du registre : le suivi peut précéder la fiche")
        void ficheAbsente() {
            dossierGarni();
            usagers.contenu.clear();

            assertThatCode(this::rien).doesNotThrowAnyException();
            assertThat(redacteur.recu.profil().ageAnnees()).isZero();
            assertThat(redacteur.recu.profil().sexe()).isEqualTo("non précisé");
        }

        private void rien() {
            produire();
        }

        @Test
        @DisplayName("marque les valeurs hors seuil, avec le seuil qui s'appliquait")
        void seuilsAppliques() {
            dossierGarni();
            produire();

            assertThat(redacteur.recu.mesures()).isNotEmpty();
            assertThat(redacteur.recu.mesures())
                    .allMatch(DonneesAInterpreter.PointObserve::horsSeuil);
            assertThat(redacteur.recu.mesures().get(0).seuilApplicable()).isNotBlank();
        }

        @Test
        @DisplayName("rend les réponses en libellés, non en codes techniques")
        void libellesDeQuestions() {
            dossierGarni();
            produire();

            assertThat(redacteur.recu.reponses()).hasSize(1);
            assertThat(redacteur.recu.reponses().get(0).titre()).isEqualTo("Suivi hebdomadaire MPOC");
            assertThat(redacteur.recu.reponses().get(0).lignes())
                    .extracting(DonneesAInterpreter.LigneDeReponse::question)
                    .containsExactly("Êtes-vous essoufflée au repos ?");
        }

        @Test
        @DisplayName("compte l'adhérence par statut, et n'y met que la fenêtre demandée")
        void adherenceObservee() {
            /*
             * Ces quatre nombres décident de la lecture : trois mesures manquées sur quatre ne se
             * lisent pas comme trois manquées sur quarante. Les compter ensemble, ou y inclure des
             * occurrences antérieures à la fenêtre, ferait paraître une adhérence stable là où
             * elle vient de s'effondrer — ou l'inverse.
             */
            dossierGarni();
            occurrence(StatutMesureAttendue.SATISFAITE, MAINTENANT.minus(Duration.ofDays(1)));
            occurrence(StatutMesureAttendue.SATISFAITE, MAINTENANT.minus(Duration.ofDays(2)));
            occurrence(StatutMesureAttendue.NON_PRISE, MAINTENANT.minus(Duration.ofDays(3)));
            occurrence(StatutMesureAttendue.PRISE_NON_TRANSMISE, MAINTENANT.minus(Duration.ofDays(4)));
            occurrence(StatutMesureAttendue.PLANIFIEE, MAINTENANT.plus(Duration.ofDays(1)));
            occurrence(StatutMesureAttendue.NON_PRISE, MAINTENANT.minus(Duration.ofDays(40)));

            produire();

            var adherence = redacteur.recu.adherence();
            assertThat(adherence.satisfaites()).isEqualTo(2);
            assertThat(adherence.nonPrises())
                    .as("celle d'il y a quarante jours est hors de la fenêtre de quatorze")
                    .isEqualTo(1);
            assertThat(adherence.prisesNonTransmises()).isEqualTo(1);
            assertThat(adherence.attendues())
                    .as("une occurrence encore planifiée n'est ni tenue ni manquée")
                    .isEqualTo(4);
        }

        @Test
        @DisplayName("sans occurrence, l'adhérence est nulle plutôt qu'absente")
        void adherenceSansOccurrence() {
            // Une adhérence absente laisserait le rédacteur conclure de son silence ; « zéro sur
            // zéro » dit qu'aucune mesure n'était attendue, ce qui n'est pas un défaut d'adhésion.
            dossierGarni();

            produire();

            assertThat(redacteur.recu.adherence().attendues()).isZero();
        }

        @Test
        @DisplayName("écarte ce qui précède la fenêtre demandée")
        void fenetreRespectee() {
            dossierGarni();
            Instant ancienne = MAINTENANT.minus(Duration.ofDays(40));
            mesures.enregistrer(Mesure.automatique(USAGER, CAPITALE, Parametre.SATURATION_OXYGENE,
                    new BigDecimal("70"), ancienne, ancienne.plusSeconds(10), "OXY-001"));

            interpreter().executer(infirmiere(), new InterpreterLeDossier.Commande(USAGER,
                    SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, 14));

            assertThat(redacteur.recu.mesures())
                    .noneMatch(point -> point.valeur().compareTo(new BigDecimal("70")) == 0);
        }

        @Test
        @DisplayName("transmet le motif de la demande, qui oriente la lecture")
        void motifTransmis() {
            dossierGarni();
            interpreter().executer(infirmiere(), new InterpreterLeDossier.Commande(USAGER,
                    SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, 14,
                    "Tousse depuis trois jours selon sa fille."));

            assertThat(redacteur.recu.motifDeLaDemande())
                    .isEqualTo("Tousse depuis trois jours selon sa fille.");
            assertThat(redacteur.recu.exposeSansIdentifiantDirect())
                    .contains("Motif de la demande");
        }

        @Test
        @DisplayName("refuse un motif trop long et une fenêtre déraisonnable")
        void bornesDeLaCommande() {
            assertThatThrownBy(() -> new InterpreterLeDossier.Commande(USAGER,
                    SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, 14, "m".repeat(301)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new InterpreterLeDossier.Commande(USAGER,
                    SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, 91))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new InterpreterLeDossier.Commande(null,
                    SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, 14))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(new InterpreterLeDossier.Commande(USAGER,
                    SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, 0).joursDeFenetre())
                    .isEqualTo(InterpreterLeDossier.JOURS_PAR_DEFAUT);
        }
    }

    @Nested
    @DisplayName("Le consentement à l'aide automatisée")
    class ConsentementALAide {

        @Test
        @DisplayName("est exigé : sans décision consignée, aucune lecture n'est produite")
        void refusParDefaut() {
            dossierGarni();
            consentementsDAide.contenu.clear();

            assertThatThrownBy(AideALInterpretationTest.this::produire)
                    .isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("Aucune décision");
            assertThat(syntheses.contenu).isEmpty();
        }

        @Test
        @DisplayName("refusé, il empêche la lecture et le dit sans ambiguïté")
        void refusExprime() {
            dossierGarni();
            consentir(false, false);

            assertThatThrownBy(AideALInterpretationTest.this::produire)
                    .isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("a refusé");
        }

        @Test
        @DisplayName("accordé sans sortie du parc, il autorise le rédacteur local et refuse le distant")
        void distinctionDesDeuxRisques() {
            dossierGarni();
            consentir(true, false);

            redacteur.transmetHorsDuParc = false;
            assertThatCode(AideALInterpretationTest.this::produire).doesNotThrowAnyException();

            syntheses.contenu.clear();
            redacteur.transmetHorsDuParc = true;
            assertThatThrownBy(AideALInterpretationTest.this::produire)
                    .isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("sortent de l'établissement");
        }

        @Test
        @DisplayName("se consigne, se consulte et se révise depuis l'espace de l'usager")
        void gestion() {
            dossierGarni();
            GererLeConsentementALAide gestion =
                    new GererLeConsentementALAide(consentementsDAide, episodes, sousAutorisation(), horloge);

            GererLeConsentementALAide.Decision avant = gestion.consulter(infirmiere(), USAGER);
            assertThat(avant.sollicite()).isTrue();
            assertThat(avant.lectureActuellementPossible()).isTrue();

            ContexteAutorisation usagerLuiMeme =
                    contexte(USAGER.toString(), CAPITALE, Role.ROLE_TS_USAGER);
            GererLeConsentementALAide.Decision apres = gestion.decider(usagerLuiMeme,
                    new GererLeConsentementALAide.Commande(USAGER, false, false,
                            "Je préfère que ce soit mon infirmière qui lise."));

            assertThat(apres.accorde()).isFalse();
            assertThat(apres.lectureActuellementPossible()).isFalse();
            assertThat(apres.recueilliPar()).isEqualTo(USAGER.toString());
            assertThat(apres.redacteurConfigure()).isEqualTo("rédacteur d'essai");
        }

        @Test
        @DisplayName("n'est jamais consigné par un proche aidant, fût-il consenti au dossier")
        void procheExclu() {
            dossierGarni();
            consentements.enregistrer(Consentement.accorder(USAGER, CAPITALE,
                    new Consentement.Beneficiaire("proche.fille", TypesDeBeneficiaireDEssai.PROCHE_AIDANT,
                            PorteeConsentement.soutienComplet()),
                    MAINTENANT.minus(Duration.ofDays(5)), "inf.tremblay"));
            GererLeConsentementALAide gestion =
                    new GererLeConsentementALAide(consentementsDAide, episodes, sousAutorisation(), horloge);

            assertThatThrownBy(() -> gestion.decider(
                    contexte("proche.fille", CAPITALE, Role.ROLE_TS_PROCHE),
                    new GererLeConsentementALAide.Commande(USAGER, true, true, null)))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("distingue « jamais sollicité » de « refusé »")
        void jamaisSollicite() {
            dossierGarni();
            consentementsDAide.contenu.clear();
            GererLeConsentementALAide gestion =
                    new GererLeConsentementALAide(consentementsDAide, episodes, sousAutorisation(), horloge);

            GererLeConsentementALAide.Decision decision = gestion.consulter(infirmiere(), USAGER);
            assertThat(decision.sollicite()).isFalse();
            assertThat(decision.accorde()).isFalse();
            assertThat(decision.decideA()).isNull();
        }

        @Test
        @DisplayName("ne se consigne pas sans suivi ouvert")
        void suiviRequis() {
            GererLeConsentementALAide gestion =
                    new GererLeConsentementALAide(consentementsDAide, episodes, sousAutorisation(), horloge);

            assertThatThrownBy(() -> gestion.decider(infirmiere(),
                    new GererLeConsentementALAide.Commande(USAGER, true, true, null)))
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("Autorisation écrite de l'organisme quand un modèle rédige (FONC-S13, ADR-0020)")
    class AutorisationDeLIa {

        private static final LocalDate JANVIER = LocalDate.parse("2027-01-01");

        private AutorisationIa autorisation(LocalDate du, LocalDate au) {
            return new AutorisationIa(UUID.randomUUID(), new TermesDeLAutorisationIa(
                    new EcritDeLOrganisme("CIUSSS-CN/2027-004", JANVIER), new PeriodeDeValidite(du, au),
                    new RubriquesDeLAutorisationIa("Aide à l'interprétation", "Mesures et questionnaires",
                            Set.of(CategorieDeRenseignements.RENSEIGNEMENTS_DE_SANTE), "Revue humaine",
                            "Anthropic", "États-Unis"), null),
                    new TraceDeSaisie("exploitation", MAINTENANT.minus(Duration.ofDays(300))), null);
        }

        private void inscrire(AutorisationIa autorisation) {
            registreIa = new RegistreDesAutorisationsIa(CAPITALE, List.of(autorisation));
        }

        private AutorisationIa retiree() {
            LocalDate hier = LocalDate.ofInstant(MAINTENANT, ZoneOffset.UTC).minusDays(1);
            return autorisation(JANVIER, null).decider(new DecisionDeLOrganisme(NatureDeLaDecisionIa.RETRAIT,
                    new EcritDeLOrganisme("CIUSSS-CN/2027-031", hier), hier, "Risque pour la confidentialité",
                    new TraceDeSaisie("exploitation", MAINTENANT.minus(Duration.ofDays(1)))), hier);
        }

        private GererLeConsentementALAide.Decision decision() {
            return new GererLeConsentementALAide(consentementsDAide, episodes, sousAutorisation(), horloge)
                    .consulter(infirmiere(), USAGER);
        }

        @Test
        @DisplayName("des règles déterministes ne sont pas de l'IA : la lecture se produit sans rien demander au registre")
        void reglesSansAutorisation() {
            dossierGarni();

            assertThatCode(AideALInterpretationTest.this::produire).doesNotThrowAnyException();
            assertThat(decision().redacteurFondeSurUnModele()).isFalse();
            assertThat(decision().empechementDeLAutorisationIa()).isNull();
            assertThat(decision().lectureActuellementPossible()).isTrue();
        }

        @Test
        @DisplayName("un modèle, autorisation en vigueur : la lecture est produite et la fiche le dit")
        void modeleAutorise() {
            dossierGarni();
            redacteur.fondeSurUnModele = true;
            inscrire(autorisation(JANVIER, null));

            SyntheseClinique produite = produire();

            assertThat(redacteur.recu).isNotNull();
            assertThat(syntheses.contenu).containsExactly(produite);
            GererLeConsentementALAide.Decision etat = decision();
            assertThat(etat.redacteurFondeSurUnModele()).isTrue();
            assertThat(etat.empechementDeLAutorisationIa()).isNull();
            assertThat(etat.lectureActuellementPossible()).isTrue();
        }

        @Test
        @DisplayName("un modèle, aucune autorisation inscrite : refusé avec la raison, le rédacteur n'est jamais appelé")
        void modeleSansAutorisation() {
            dossierGarni();
            redacteur.fondeSurUnModele = true;

            assertThatThrownBy(AideALInterpretationTest.this::produire)
                    .isInstanceOf(AutorisationIaRequise.class)
                    .hasMessageContaining("modèle d'intelligence artificielle")
                    .hasMessageContaining("aucune autorisation écrite de l'organisme n'est inscrite")
                    .hasMessageContaining("10.26");
            assertThat(redacteur.recu).as("aucune donnée assemblée ni transmise").isNull();
            assertThat(syntheses.contenu).isEmpty();
            GererLeConsentementALAide.Decision etat = decision();
            assertThat(etat.accorde()).as("le consentement de la personne n'est pas en cause").isTrue();
            assertThat(etat.lectureActuellementPossible()).isFalse();
            assertThat(etat.empechementDeLAutorisationIa())
                    .isEqualTo("aucune autorisation écrite de l'organisme n'est inscrite au registre");
        }

        @Test
        @DisplayName("un modèle, autorisation expirée : refusé, la date d'expiration est dite")
        void modeleAutorisationExpiree() {
            dossierGarni();
            redacteur.fondeSurUnModele = true;
            inscrire(autorisation(JANVIER, LocalDate.parse("2027-06-30")));

            assertThatThrownBy(AideALInterpretationTest.this::produire)
                    .isInstanceOf(AutorisationIaRequise.class)
                    .hasMessageContaining("« CIUSSS-CN/2027-004 » a expiré le 2027-06-30");
            assertThat(redacteur.recu).isNull();
        }

        @Test
        @DisplayName("retirée : plus aucune lecture, ni resservie; celles déjà produites restent lisibles et se statuent")
        void retraitNEffacePasLeDossier() {
            dossierGarni();
            redacteur.fondeSurUnModele = true;
            inscrire(autorisation(JANVIER, null));
            SyntheseClinique avantLeRetrait = produire();
            redacteur.recu = null;

            inscrire(retiree());

            assertThatThrownBy(AideALInterpretationTest.this::produire)
                    .as("la lecture récente non relue n'est pas resservie comme une nouvelle")
                    .isInstanceOf(AutorisationIaRequise.class)
                    .hasMessageContaining("« CIUSSS-CN/2027-004 » a été retirée");
            assertThat(redacteur.recu).isNull();
            assertThat(consulter().deLUsager(infirmiere(), USAGER, 5)).hasSize(1);
            assertThat(consulter().enAttenteDeRevue(infirmiere(), 5)).hasSize(1);
            SyntheseClinique statuee = new StatuerUneSynthese(syntheses,
                    PorteesDEssai.duDossier(consentements, horloge), horloge)
                    .executer(infirmiere(), new StatuerUneSynthese.Commande(avantLeRetrait.identifiant(),
                            RevueProfessionnelle.Statut.VALIDEE, null));
            assertThat(statuee.estStatuee()).as("la validation humaine reste due").isTrue();
            assertThat(decision().empechementDeLAutorisationIa()).contains("a été retirée");
        }

        @Test
        @DisplayName("le registre d'un autre établissement n'autorise rien ici")
        void autreEtablissement() {
            dossierGarni();
            redacteur.fondeSurUnModele = true;
            registreIa = new RegistreDesAutorisationsIa(ABITIBI, List.of(autorisation(JANVIER, null)));

            assertThatThrownBy(AideALInterpretationTest.this::produire).isInstanceOf(AutorisationIaRequise.class);
        }
    }

    @Nested
    @DisplayName("Qui peut demander une lecture")
    class Habilitations {

        @Test
        @DisplayName("le pilotage clinique lit les synthèses, mais n'en provoque aucune")
        void pilotageLitSansProvoquer() {
            dossierGarni();
            SyntheseClinique produite = produire();

            ContexteAutorisation pilote = contexte("pilote.clinique", CAPITALE, Role.ROLE_TS_PILOTAGE);
            assertThat(consulter().deLUsager(pilote, USAGER, 5)).hasSize(1);
            assertThat(consulter().parIdentifiant(pilote, produite.identifiant()).resume())
                    .isNotBlank();

            assertThatThrownBy(() -> interpreter().executer(pilote,
                    new InterpreterLeDossier.Commande(USAGER,
                            SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, 14)))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("l'usager demande la lecture de son propre dossier, jamais de celui d'un autre")
        void usagerPourLuiMeme() {
            dossierGarni();
            ContexteAutorisation luiMeme = contexte(USAGER.toString(), CAPITALE, Role.ROLE_TS_USAGER);

            assertThatCode(() -> interpreter().executer(luiMeme,
                    new InterpreterLeDossier.Commande(USAGER,
                            SyntheseClinique.Declencheur.QUESTIONNAIRE_REPONDU, 14)))
                    .doesNotThrowAnyException();

            ContexteAutorisation autre = contexte("22222222-2222-4222-8222-222222222222", CAPITALE,
                    Role.ROLE_TS_USAGER);
            assertThatThrownBy(() -> interpreter().executer(autre,
                    new InterpreterLeDossier.Commande(USAGER,
                            SyntheseClinique.Declencheur.QUESTIONNAIRE_REPONDU, 14)))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("un proche aidant consenti lit l'extrait relu, ni la synthèse entière ni ne provoque de lecture")
        void procheLitSansProvoquer() {
            dossierGarni();
            produire();
            consentements.enregistrer(Consentement.accorder(USAGER, CAPITALE,
                    new Consentement.Beneficiaire("proche.fille", TypesDeBeneficiaireDEssai.PROCHE_AIDANT,
                            PorteeConsentement.soutienComplet()),
                    MAINTENANT.minus(Duration.ofDays(5)), "inf.tremblay"));
            ContexteAutorisation proche = contexte("proche.fille", CAPITALE, Role.ROLE_TS_PROCHE);

            // Son titre d'accès vaut pour l'extrait qui lui est destiné, une fois relu; la synthèse
            // entière exige la consultation des interprétations, qu'il n'a pas (DYN-09).
            assertThatCode(() -> consulter().pourLUsager(proche, USAGER, 5)).doesNotThrowAnyException();
            assertThatThrownBy(() -> consulter().deLUsager(proche, USAGER, 5))
                    .isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("telesurveillance.interpretations.consulter");
            assertThatThrownBy(() -> interpreter().executer(proche,
                    new InterpreterLeDossier.Commande(USAGER,
                            SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, 14)))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("un intervenant d'un autre établissement ne voit rien")
        void cloisonnement() {
            dossierGarni();
            produire();
            ContexteAutorisation ailleurs = contexte("inf.abitibi", ABITIBI, Role.ROLE_TS_INTERVENANT);

            assertThat(consulter().deLUsager(ailleurs, USAGER, 5)).isEmpty();
            assertThat(consulter().enAttenteDeRevue(ailleurs, 5)).isEmpty();
        }
    }

    @Nested
    @DisplayName("La production d'une lecture")
    class Production {

        @Test
        @DisplayName("refuse un dossier sans épisode ouvert")
        void episodeRequis() {
            consentir(true, true);
            assertThatThrownBy(AideALInterpretationTest.this::produire)
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("refuse un dossier vide plutôt que de faire inventer une lecture")
        void dossierVide() {
            episodes.enregistrer(EpisodeSuivi.activer(
                    new OuvertureEpisode(USAGER, CAPITALE, "MPOC-STANDARD", 1, null),
                    MAINTENANT.minus(Duration.ofDays(30)), "pilote.clinique"));
            consentir(true, true);

            assertThatThrownBy(AideALInterpretationTest.this::produire)
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("rien à interpréter");
            assertThat(redacteur.recu).isNull();
        }

        @Test
        @DisplayName("ressert la lecture récente non relue plutôt que d'en produire une deuxième")
        void pasDeDoublon() {
            dossierGarni();
            SyntheseClinique premiere = produire();
            SyntheseClinique seconde = produire();

            assertThat(seconde.identifiant()).isEqualTo(premiere.identifiant());
            assertThat(syntheses.contenu).hasSize(1);
        }

        @Test
        @DisplayName("en produit une nouvelle dès que la précédente a été relue")
        void relectureApresRevue() {
            dossierGarni();
            SyntheseClinique premiere = produire();
            syntheses.statuer(premiere.statuer(new RevueProfessionnelle("inf.tremblay",
                    RevueProfessionnelle.Statut.VALIDEE, null, MAINTENANT)));

            SyntheseClinique seconde = produire();
            assertThat(seconde.identifiant()).isNotEqualTo(premiere.identifiant());
        }

        @Test
        @DisplayName("laisse remonter l'indisponibilité du rédacteur sans rien enregistrer")
        void redacteurEnPanne() {
            dossierGarni();
            redacteur.panne = new InterpretationIndisponible("quota atteint");

            assertThatThrownBy(AideALInterpretationTest.this::produire)
                    .isInstanceOf(InterpretationIndisponible.class);
            assertThat(syntheses.contenu).isEmpty();
        }
    }

    @Nested
    @DisplayName("La revue et ses suites")
    class RevueEtSuites {

        private StatuerUneSynthese statuer() {
            return new StatuerUneSynthese(syntheses, PorteesDEssai.duDossier(consentements, horloge), horloge);
        }

        private RetenirUneRecommandation retenir() {
            return new RetenirUneRecommandation(new RetenirUneRecommandation.Depots(syntheses, episodes, taches), new CyclesDeVieDEssai(horloge).cycles(), PorteesDEssai.duDossier(consentements, horloge), horloge);
        }

        @Test
        @DisplayName("le pilotage clinique ne statue pas sur une situation qu'il ne suit pas")
        void pilotageNeStatuePas() {
            dossierGarni();
            SyntheseClinique produite = produire();

            assertThatThrownBy(() -> statuer().executer(
                    contexte("pilote.clinique", CAPITALE, Role.ROLE_TS_PILOTAGE),
                    new StatuerUneSynthese.Commande(produite.identifiant(),
                            RevueProfessionnelle.Statut.VALIDEE, null)))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("la revue est signée du nom de qui l'a faite, et sort la lecture de la file")
        void revueSignee() {
            dossierGarni();
            SyntheseClinique produite = produire();

            // La synthèse rendue est celle qu'on vient de statuer : l'écran l'affiche sans relire.
            SyntheseClinique statuee = statuer().executer(infirmiere(),
                    new StatuerUneSynthese.Commande(produite.identifiant(),
                            RevueProfessionnelle.Statut.VALIDEE, null));
            assertThat(statuee.identifiant()).isEqualTo(produite.identifiant());
            assertThat(statuee.estStatuee()).isTrue();

            ConsulterLesSyntheses.VueSynthese vue =
                    consulter().parIdentifiant(infirmiere(), produite.identifiant());
            assertThat(vue.statuee()).isTrue();
            assertThat(vue.opposable()).isTrue();
            assertThat(vue.revue().auteur()).isEqualTo("inf.tremblay");
            assertThat(consulter().enAttenteDeRevue(infirmiere(), 10)).isEmpty();
        }

        @Test
        @DisplayName("écartée, elle demeure au dossier avec son motif mais n'est plus opposable")
        void ecarteeDemeure() {
            dossierGarni();
            SyntheseClinique produite = produire();

            statuer().executer(infirmiere(), new StatuerUneSynthese.Commande(produite.identifiant(),
                    RevueProfessionnelle.Statut.ECARTEE, "capteur mal positionné"));

            ConsulterLesSyntheses.VueSynthese vue =
                    consulter().parIdentifiant(infirmiere(), produite.identifiant());
            assertThat(vue.opposable()).isFalse();
            assertThat(vue.revue().commentaire()).isEqualTo("capteur mal positionné");
            assertThat(consulter().deLUsager(infirmiere(), USAGER, 5)).hasSize(1);
        }

        @Test
        @DisplayName("aucune tâche ne s'ouvre depuis une lecture que personne n'a relue")
        void pasDeTacheAvantRevue() {
            dossierGarni();
            SyntheseClinique produite = produire();

            assertThatThrownBy(() -> retenir().executer(infirmiere(),
                    new RetenirUneRecommandation.Commande(produite.identifiant(), 0)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("pas été validée");
            assertThat(taches.contenu).isEmpty();
        }

        @Test
        @DisplayName("une suite n'ouvre aucune tâche quand le suivi de la personne est clos")
        void pasDeTacheSurUnSuiviClos() {
            dossierGarni();
            SyntheseClinique produite = produire();
            statuer().executer(infirmiere(), new StatuerUneSynthese.Commande(produite.identifiant(),
                    RevueProfessionnelle.Statut.VALIDEE, null));
            var episode = episodes.episodeOuvertDe(infirmiere(), USAGER).orElseThrow();
            episode.clore(ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi.HOSPITALISATION,
                    "Admis au centre hospitalier", "inf.tremblay", MAINTENANT);
            episodes.enregistrer(episode);

            assertThatThrownBy(() -> retenir().executer(infirmiere(),
                    new RetenirUneRecommandation.Commande(produite.identifiant(), 0)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("suivi de cette personne est clos");
            assertThat(taches.contenu).isEmpty();
        }

        @Test
        @DisplayName("retenue après revue, la suite ouvre une tâche d'origine « interprétation »")
        void tacheOuverte() {
            dossierGarni();
            SyntheseClinique produite = produire();
            statuer().executer(infirmiere(), new StatuerUneSynthese.Commande(produite.identifiant(),
                    RevueProfessionnelle.Statut.VALIDEE, null));

            RetenirUneRecommandation.Resultat resultat = retenir().executer(infirmiere(),
                    new RetenirUneRecommandation.Commande(produite.identifiant(), 0));

            assertThat(resultat.dejaOuverte()).isFalse();
            assertThat(resultat.libelle()).isEqualTo("Joindre l'usagère");
            assertThat(resultat.echeance()).isEqualTo(MAINTENANT.plus(Duration.ofHours(4)));
            assertThat(taches.contenu).hasSize(1);
            assertThat(taches.contenu.get(0).origine()).isEqualTo(OrigineTache.INTERPRETATION);
            assertThat(taches.contenu.get(0).creePar()).isEqualTo("inf.tremblay");
        }

        @Test
        @DisplayName("retenue deux fois, elle n'ouvre qu'une tâche")
        void dedoublonnee() {
            dossierGarni();
            SyntheseClinique produite = produire();
            statuer().executer(infirmiere(), new StatuerUneSynthese.Commande(produite.identifiant(),
                    RevueProfessionnelle.Statut.VALIDEE, null));

            retenir().executer(infirmiere(),
                    new RetenirUneRecommandation.Commande(produite.identifiant(), 0));
            RetenirUneRecommandation.Resultat seconde = retenir().executer(infirmiere(),
                    new RetenirUneRecommandation.Commande(produite.identifiant(), 0));

            assertThat(seconde.dejaOuverte()).isTrue();
            assertThat(taches.contenu).hasSize(1);
        }

        @Test
        @DisplayName("refuse un rang de suite qui n'existe pas, et une synthèse inconnue")
        void rangsEtIntrouvables() {
            dossierGarni();
            SyntheseClinique produite = produire();
            statuer().executer(infirmiere(), new StatuerUneSynthese.Commande(produite.identifiant(),
                    RevueProfessionnelle.Statut.VALIDEE, null));

            assertThatThrownBy(() -> retenir().executer(infirmiere(),
                    new RetenirUneRecommandation.Commande(produite.identifiant(), 7)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> retenir().executer(infirmiere(),
                    new RetenirUneRecommandation.Commande(UUID.randomUUID(), 0)))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> statuer().executer(infirmiere(),
                    new StatuerUneSynthese.Commande(UUID.randomUUID(),
                            RevueProfessionnelle.Statut.VALIDEE, null)))
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("Ce que l'usager voit")
    class VueDeLUsager {

        @Test
        @DisplayName("rien avant que son équipe de soins n'ait relu")
        void rienAvantRevue() {
            dossierGarni();
            produire();
            ContexteAutorisation luiMeme = contexte(USAGER.toString(), CAPITALE, Role.ROLE_TS_USAGER);

            assertThat(consulter().pourLUsager(luiMeme, USAGER, null)).isEmpty();
        }

        @Test
        @DisplayName("le rapport relu, sans les pistes cliniques")
        void rapportSansPistes() {
            dossierGarni();
            SyntheseClinique produite = produire();
            new StatuerUneSynthese(syntheses, PorteesDEssai.duDossier(consentements, horloge), horloge).executer(infirmiere(),
                    new StatuerUneSynthese.Commande(produite.identifiant(),
                            RevueProfessionnelle.Statut.VALIDEE, null));
            ContexteAutorisation luiMeme = contexte(USAGER.toString(), CAPITALE, Role.ROLE_TS_USAGER);

            List<ConsulterLesSyntheses.VueExtrait> rapports =
                    consulter().pourLUsager(luiMeme, USAGER, null);

            assertThat(rapports).hasSize(1);
            /*
             * Le rapport rendu à l'usagère porte le résumé écrit pour elle, non celui écrit pour
             * l'équipe : c'est ce dernier qui parlait de seuils et d'alertes de protocole dans un
             * espace fait pour n'en montrer aucun.
             */
            assertThat(rapports.get(0).resume()).isEqualTo(produite.resumePourLUsager());
            assertThat(rapports.get(0).resume()).isNotEqualTo(produite.resume());
            assertThat(rapports.get(0).resume())
                    .doesNotContainIgnoringCase("seuil")
                    .doesNotContainIgnoringCase("alerte")
                    .doesNotContainIgnoringCase("protocole");
            assertThat(rapports.get(0).reluPar()).isEqualTo("inf.tremblay");
            assertThat(rapports.get(0).recommandations()).isNotEmpty();
            assertThat(rapports.get(0).niveauLibelle()).isEqualTo("À évaluer");
        }
    }

    @Nested
    @DisplayName("La file des lectures en attente")
    class FileDAttente {

        @Test
        @DisplayName("présente les lectures non relues, borne la limite demandée")
        void fileEtBornes() {
            dossierGarni();
            produire();

            assertThat(consulter().enAttenteDeRevue(infirmiere(), null)).hasSize(1);
            assertThat(consulter().enAttenteDeRevue(infirmiere(), 500)).hasSize(1);
            assertThat(consulter().deLUsager(infirmiere(), USAGER, -3)).hasSize(1);
        }

        @Test
        @DisplayName("n'est ouverte à personne d'autre qu'aux professionnels")
        void reserveeAuxProfessionnels() {
            dossierGarni();
            produire();
            ContexteAutorisation luiMeme = contexte(USAGER.toString(), CAPITALE, Role.ROLE_TS_USAGER);

            assertThatThrownBy(() -> consulter().enAttenteDeRevue(luiMeme, 10))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("dit la lecture périmée passé sa durée de pertinence")
        void peremption() {
            dossierGarni();
            SyntheseClinique produite = produire();

            ConsulterLesSyntheses plusTard = new ConsulterLesSyntheses(syntheses, PorteesDEssai.duDossier(consentements, horloge),
                    Clock.fixed(MAINTENANT.plus(Duration.ofDays(4)), ZoneOffset.UTC));
            assertThat(plusTard.parIdentifiant(infirmiere(), produite.identifiant()).perimee())
                    .isTrue();
        }
    }

    @Nested
    @DisplayName("Ce que la vue transportée rend de la synthèse")
    class VueTransportee {

        private StatuerUneSynthese statuer() {
            return new StatuerUneSynthese(syntheses, PorteesDEssai.duDossier(consentements, horloge), horloge);
        }

        /**
         * Une vue est un mappage, et un mappage se trompe silencieusement.
         *
         * <p>Rien dans le type ne dit qu'un champ a été oublié, interverti avec son voisin de même
         * type, ou rendu vide. Les tests existants n'en lisaient qu'un ou deux champs à la fois —
         * ceux qui les intéressaient —, si bien qu'une observation perdue en chemin, ou une piste
         * rendue sans ses éléments à vérifier, n'aurait fait échouer personne. La personne soignante
         * lit pourtant cette vue, et rien d'autre.
         */
        @Test
        @DisplayName("chaque champ arrive, y compris les listes imbriquées")
        void tousLesChampsArrivent() {
            dossierGarni();
            SyntheseClinique produite = produire();

            ConsulterLesSyntheses.VueSynthese vue =
                    consulter().parIdentifiant(infirmiere(), produite.identifiant());

            assertThat(vue.identifiant()).isEqualTo(produite.identifiant().toString());
            assertThat(vue.usager()).isEqualTo(USAGER.toString());
            assertThat(vue.declencheur())
                    .isEqualTo(SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE.libelle());
            assertThat(vue.redigeeA()).isEqualTo(produite.redigeeA());
            assertThat(vue.fenetreDebut()).isEqualTo(produite.fenetreDebut());
            assertThat(vue.fenetreFin()).isEqualTo(produite.fenetreFin());
            assertThat(vue.sourcesLues()).isEqualTo(produite.sourcesLues());
            assertThat(vue.niveau()).isEqualTo(NiveauDePreoccupation.A_EVALUER.name());
            assertThat(vue.niveauLibelle()).isEqualTo(NiveauDePreoccupation.A_EVALUER.libelle());
            assertThat(vue.resume()).isEqualTo("Trois désaturations en quarante-huit heures.");
            assertThat(vue.signature()).isEqualTo("rédacteur d'essai");
            assertThat(vue.etat()).isEqualTo(produite.etatLisible());
            assertThat(vue.statuee()).isFalse();
            assertThat(vue.opposable()).isFalse();
            assertThat(vue.perimee()).isFalse();
            assertThat(vue.revue()).as("nul tant que personne n'a relu").isNull();

            assertThat(vue.observations()).singleElement().satisfies(observation -> {
                assertThat(observation.sujet()).isEqualTo("Saturation en oxygène");
                assertThat(observation.constat()).isEqualTo("trois relevés sous le plancher");
                assertThat(observation.appui())
                        .isEqualTo("88 %, 89 %, 88 % les 13, 14 et 15 novembre");
            });

            assertThat(vue.pistes()).singleElement().satisfies(piste -> {
                assertThat(piste.intitule()).isEqualTo("Exacerbation possible");
                assertThat(piste.raisonnement()).isEqualTo("désaturation répétée");
                assertThat(piste.certitude())
                        .isEqualTo(PisteClinique.Certitude.MODEREE.libelle());
                assertThat(piste.elementsAVerifier()).containsExactly("auscultation");
            });

            assertThat(vue.recommandations()).singleElement().satisfies(recommandation -> {
                assertThat(recommandation.libelle()).isEqualTo("Joindre l'usagère");
                assertThat(recommandation.delaiEnHeures()).isEqualTo(4);
                assertThat(recommandation.justification()).isEqualTo("désaturation répétée");
            });
        }

        @Test
        @DisplayName("la liste d'un usager et la file de revue rendent la même vue complète")
        void listesEtFileRendentLaMemeVue() {
            // Trois chemins mènent à la même vue. Un mappage correct sur l'un et fautif sur l'autre
            // donnerait un écran juste et un autre vide, selon la porte empruntée.
            dossierGarni();
            produire();

            assertThat(consulter().deLUsager(infirmiere(), USAGER, 5)).singleElement()
                    .satisfies(vue -> assertThat(vue.observations()).isNotEmpty());
            assertThat(consulter().enAttenteDeRevue(infirmiere(), 5)).singleElement()
                    .satisfies(vue -> assertThat(vue.recommandations()).isNotEmpty());
        }

        @Test
        @DisplayName("l'extrait destiné à l'usagère porte son résumé à elle, et ses recommandations")
        void extraitPourLUsagere() {
            /*
             * Deux résumés coexistent : celui de l'équipe et celui de l'usagère, écrit dans ses
             * mots. Les intervertir ferait lire à une personne inquiète « trois désaturations en
             * quarante-huit heures » là où on avait pris soin d'écrire autre chose.
             */
            dossierGarni();
            SyntheseClinique produite = produire();
            statuer().executer(infirmiere(), new StatuerUneSynthese.Commande(produite.identifiant(),
                    RevueProfessionnelle.Statut.VALIDEE, null));

            assertThat(consulter().pourLUsager(infirmiere(), USAGER, 5)).singleElement()
                    .satisfies(extrait -> {
                        assertThat(extrait.resume())
                                .isEqualTo("Vos mesures des derniers jours ont été relues "
                                        + "par votre équipe de soins.");
                        assertThat(extrait.niveau()).isEqualTo(NiveauDePreoccupation.A_EVALUER.name());
                        assertThat(extrait.niveauLibelle())
                                .isEqualTo(NiveauDePreoccupation.A_EVALUER.libelle());
                        assertThat(extrait.recommandations()).singleElement()
                                .extracting(ConsulterLesSyntheses.VueRecommandation::libelle)
                                .isEqualTo("Joindre l'usagère");
                        assertThat(extrait.reluPar()).isEqualTo("inf.tremblay");
                    });
        }

        @Test
        @DisplayName("une limite absente, nulle ou négative retombe sur la valeur par défaut")
        void limiteBornee() {
            /*
             * La borne protège le serveur autant que l'écran. « 0 » et « -1 » viennent d'un client,
             * jamais d'un humain : les traiter comme « aucune limite » ferait ramener l'historique
             * entier d'un usager suivi depuis quatorze mois.
             */
            dossierGarni();
            produire();

            for (Integer limite : new Integer[] {null, 0, -1}) {
                assertThat(consulter().deLUsager(infirmiere(), USAGER, limite))
                        .as("limite %s", limite)
                        .hasSize(1);
            }
        }
    }

    @Nested
    @DisplayName("L'ordre et le tri de ce qui est transmis au rédacteur")
    class OrdreDesDonnees {

        @Test
        @DisplayName("un dossier sans rien d'observé est refusé, et le refus dit la fenêtre en clair")
        void refusLisible() {
            /*
             * Le message annonçait littéralement « %d derniers jours » : « formatted » ne
             * s'appliquait qu'au second morceau de la concaténation, et le premier — celui qui
             * porte le paramètre — n'était jamais formaté. Un refus qu'on ne comprend pas envoie
             * l'utilisateur ouvrir un billet plutôt que corriger sa demande.
             */
            dossierMinimal();

            assertThatThrownBy(() -> produire())
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("14 derniers jours")
                    .hasMessageNotContaining("%d");
        }

        /**
         * L'ordre chronologique n'est pas cosmétique ici.
         *
         * <p>Le rédacteur reçoit une liste de valeurs et doit y lire une <em>évolution</em> :
         * « 88, 92, 95 » raconte une amélioration, « 95, 92, 88 » une dégradation. Les mêmes
         * chiffres dans le désordre ne racontent rien du tout, et le texte produit portera
         * néanmoins l'assurance d'une conclusion.
         */
        @Test
        @DisplayName("les points observés vont du plus ancien au plus récent")
        void pointsChronologiques() {
            dossierMinimal();
            mesure(new BigDecimal("95"), MAINTENANT.minus(Duration.ofHours(1)));
            mesure(new BigDecimal("88"), MAINTENANT.minus(Duration.ofHours(48)));
            mesure(new BigDecimal("92"), MAINTENANT.minus(Duration.ofHours(24)));

            produire();

            assertThat(redacteur.recu.mesures())
                    .extracting(DonneesAInterpreter.PointObserve::priseA)
                    .isSorted();
            assertThat(redacteur.recu.mesures())
                    .extracting(point -> point.valeur().intValue())
                    .containsExactly(88, 92, 95);
        }

        @Test
        @DisplayName("les alertes vont du plus ancien au plus récent, et s'arrêtent à la fenêtre")
        void alertesChronologiquesEtBornees() {
            dossierMinimal();
            alerte(NiveauAlerte.CRITIQUE, MAINTENANT.minus(Duration.ofDays(2)));
            alerte(NiveauAlerte.VIGILANCE, MAINTENANT.minus(Duration.ofDays(9)));
            // Hors fenêtre de quatorze jours : une alerte d'il y a deux mois ne dit rien de l'état
            // actuel, et l'inclure ferait conclure sur une situation résolue depuis longtemps.
            alerte(NiveauAlerte.CRITIQUE, MAINTENANT.minus(Duration.ofDays(60)));

            produire();

            assertThat(redacteur.recu.alertes()).hasSize(2);
            assertThat(redacteur.recu.alertes())
                    .extracting(DonneesAInterpreter.AlerteObservee::genereeA)
                    .isSorted();
        }

        @Test
        @DisplayName("une occurrence antérieure à la fenêtre ne compte pas dans l'adhérence")
        void adherenceBorneeParLaFenetre() {
            /*
             * La fenêtre demandée est celle sur laquelle porte la lecture. Y faire entrer les
             * occurrences plus anciennes ferait juger le mois écoulé sur l'année entière : un
             * usager qui a repris son suivi après une hospitalisation resterait crédité d'un taux
             * d'adhérence effondré des semaines après être redevenu assidu.
             */
            dossierMinimal();
            mesure(new BigDecimal("95"), MAINTENANT.minus(Duration.ofHours(6)));
            occurrence(StatutMesureAttendue.SATISFAITE, MAINTENANT.minus(Duration.ofDays(2)));
            occurrence(StatutMesureAttendue.NON_PRISE, MAINTENANT.minus(Duration.ofDays(90)));

            produire();

            DonneesAInterpreter.AdherenceObservee adherence = redacteur.recu.adherence();
            assertThat(adherence.satisfaites()).isEqualTo(1);
            assertThat(adherence.nonPrises())
                    .as("l'occurrence vieille de trois mois est hors de la fenêtre de quatorze jours")
                    .isZero();
        }

        @Test
        @DisplayName("chaque point dit si la valeur dépassait le seuil qui s'appliquait alors")
        void pointsMarquesHorsSeuil() {
            /*
             * Le dépassement voyage avec le point, et non recalculé par le rédacteur : le seuil
             * pouvait être différent le jour de la mesure. Marquer tous les points comme hors
             * seuil ferait conclure à une dégradation générale là où une seule valeur sortait.
             */
            dossierMinimal();
            mesure(new BigDecimal("88"), MAINTENANT.minus(Duration.ofHours(6)));
            mesure(new BigDecimal("96"), MAINTENANT.minus(Duration.ofHours(3)));

            produire();

            assertThat(redacteur.recu.mesures())
                    .extracting(DonneesAInterpreter.PointObserve::horsSeuil)
                    .containsExactly(true, false);
            assertThat(redacteur.recu.mesures())
                    .allSatisfy(point -> assertThat(point.seuilApplicable()).isNotBlank());
        }

        @Test
        @DisplayName("les réponses et leurs lignes sont ordonnées, non rendues au hasard")
        void reponsesOrdonnees() {
            /*
             * Deux tris, pour deux raisons différentes. Les réponses vont dans l'ordre où elles ont
             * été données — c'est une évolution. Les lignes d'une même réponse vont par libellé de
             * question : le rédacteur compare deux passations, et deux listes ordonnées
             * différemment ne se comparent pas.
             */
            dossierMinimal();
            mesure(new BigDecimal("95"), MAINTENANT.minus(Duration.ofHours(6)));

            VersionQuestionnaire version = new VersionQuestionnaire("MPOC-HEBDO", 1,
                    "Suivi hebdomadaire",
                    List.of(new Question("q_dyspnee", "Êtes-vous essoufflée au repos ?", null,
                                    TypeQuestion.OUI_NON, List.of(), true, null),
                            new Question("q_toux", "Avez-vous plus de toux ?", null,
                                    TypeQuestion.OUI_NON, List.of(), true, null)),
                    MAINTENANT.minus(Duration.ofDays(60)));
            questionnaires.versions.add(version);
            questionnaires.enregistrerReponse(new ReponseQuestionnaire(UUID.randomUUID(), USAGER,
                    CAPITALE, "MPOC-HEBDO", 1, MAINTENANT.minus(Duration.ofHours(2)),
                    USAGER.toString(), ModeCollecte.SAISIE_USAGER,
                    Map.of("q_toux", "oui", "q_dyspnee", "non")));
            questionnaires.enregistrerReponse(new ReponseQuestionnaire(UUID.randomUUID(), USAGER,
                    CAPITALE, "MPOC-HEBDO", 1, MAINTENANT.minus(Duration.ofDays(5)),
                    USAGER.toString(), ModeCollecte.SAISIE_USAGER,
                    Map.of("q_toux", "non", "q_dyspnee", "non")));

            produire();

            assertThat(redacteur.recu.reponses())
                    .extracting(DonneesAInterpreter.ReponseObservee::repondueA)
                    .as("de la plus ancienne à la plus récente")
                    .isSorted();
            assertThat(redacteur.recu.reponses()).allSatisfy(reponse ->
                    assertThat(reponse.lignes())
                            .extracting(DonneesAInterpreter.LigneDeReponse::question)
                            .as("les lignes d'une réponse sont ordonnées par libellé")
                            .isSorted());
        }

        @Test
        @DisplayName("l'adhérence n'additionne que les trois devenirs qui la composent")
        void adherenceParStatut() {
            dossierMinimal();
            // Le domaine refuse d'interpréter un dossier où rien n'a été observé : une adhérence
            // seule ne fait pas une lecture.
            mesure(new BigDecimal("88"), MAINTENANT.minus(Duration.ofHours(6)));
            /*
             * Une occurrence peut être satisfaite, non prise, ou prise sans être transmise — ou
             * encore planifiée, ce qui n'est aucun des trois. Compter cette dernière parmi les
             * échecs ferait chuter le taux d'adhérence d'un usager qui n'a rien manqué : il n'est
             * simplement pas encore l'heure.
             */
            occurrence(StatutMesureAttendue.SATISFAITE, MAINTENANT.minus(Duration.ofDays(1)));
            occurrence(StatutMesureAttendue.SATISFAITE, MAINTENANT.minus(Duration.ofDays(2)));
            occurrence(StatutMesureAttendue.NON_PRISE, MAINTENANT.minus(Duration.ofDays(3)));
            occurrence(StatutMesureAttendue.PRISE_NON_TRANSMISE, MAINTENANT.minus(Duration.ofDays(4)));
            occurrence(StatutMesureAttendue.PLANIFIEE, MAINTENANT.minus(Duration.ofHours(1)));

            produire();

            DonneesAInterpreter.AdherenceObservee adherence = redacteur.recu.adherence();
            assertThat(adherence.satisfaites()).isEqualTo(2);
            assertThat(adherence.nonPrises()).isEqualTo(1);
            assertThat(adherence.prisesNonTransmises()).isEqualTo(1);
            assertThat(adherence.attendues())
                    .as("l'occurrence encore planifiée ne compte dans aucune des trois colonnes")
                    .isEqualTo(4);
        }
    }

    @Nested
    @DisplayName("Ce qui arrive si le dépôt de synthèses fuit")
    class SyntheseEtrangere {

        /**
         * Une synthèse rendue par un dépôt qui aurait perdu son filtre d'établissement.
         *
         * <p>Trois cas d'utilisation la chargent puis vérifient d'où elle vient. La lecture d'une
         * synthèse est déjà une divulgation — elle cite des valeurs, des seuils et un raisonnement
         * clinique —, mais la <em>statuer</em> est pire : cela l'a rend opposable au dossier d'un
         * usager qu'on ne suit pas, signée du nom de quelqu'un qui ne l'a jamais rencontré.
         */
        private DepotSyntheses quiFuit(SyntheseClinique etrangere) {
            return new DepotsEnMemoire.Syntheses() {
                @Override
                public Optional<SyntheseClinique> parIdentifiant(ContexteAutorisation contexte,
                                                                 UUID identifiant) {
                    return Optional.of(etrangere);
                }
            };
        }

        private ContexteAutorisation ailleurs() {
            return contexte("inf.abitibi", ABITIBI, Role.ROLE_TS_INTERVENANT);
        }

        @Test
        @DisplayName("elle ne se lit pas, ne se statue pas, et n'ouvre aucune tâche")
        void refuseeParLesTroisChemins() {
            dossierGarni();
            SyntheseClinique produite = produire();
            DepotSyntheses fuite = quiFuit(produite);

            assertThatThrownBy(() -> new ConsulterLesSyntheses(fuite, PorteesDEssai.duDossier(consentements, horloge), horloge)
                    .parIdentifiant(ailleurs(), produite.identifiant()))
                    .isInstanceOf(AccesRefuse.class);

            assertThatThrownBy(() -> new StatuerUneSynthese(fuite, PorteesDEssai.duDossier(consentements, horloge), horloge).executer(ailleurs(),
                    new StatuerUneSynthese.Commande(produite.identifiant(),
                            RevueProfessionnelle.Statut.VALIDEE, null)))
                    .isInstanceOf(AccesRefuse.class);

            assertThatThrownBy(() -> new RetenirUneRecommandation(new RetenirUneRecommandation.Depots(fuite, episodes,
                    new DepotsEnMemoire.Taches()), new CyclesDeVieDEssai(horloge).cycles(), PorteesDEssai.duDossier(consentements, horloge), horloge).executer(ailleurs(),
                    new RetenirUneRecommandation.Commande(produite.identifiant(), 0)))
                    .isInstanceOf(AccesRefuse.class);
        }
    }
}
