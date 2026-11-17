package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.securite.Circonstances;
import ca.vinaitsolution.telesoin.domain.securite.Complement;
import ca.vinaitsolution.telesoin.domain.securite.CompteRenduDeMesure;
import ca.vinaitsolution.telesoin.domain.securite.Constat;
import ca.vinaitsolution.telesoin.domain.securite.CritereDeDetection;
import ca.vinaitsolution.telesoin.domain.securite.DecisionDeQualification;
import ca.vinaitsolution.telesoin.domain.securite.Decompte;
import ca.vinaitsolution.telesoin.domain.securite.Detection;
import ca.vinaitsolution.telesoin.domain.securite.EcheanceDeMesure;
import ca.vinaitsolution.telesoin.domain.securite.EtatDeLaMesure;
import ca.vinaitsolution.telesoin.domain.securite.EvenementDeSecurite;
import ca.vinaitsolution.telesoin.domain.securite.InscriptionAuRegistre;
import ca.vinaitsolution.telesoin.domain.securite.MesureDeSecurite;
import ca.vinaitsolution.telesoin.domain.securite.Observation;
import ca.vinaitsolution.telesoin.domain.securite.Ouverture;
import ca.vinaitsolution.telesoin.domain.securite.PeriodeDeSurvenance;
import ca.vinaitsolution.telesoin.domain.securite.PersonnesConcernees;
import ca.vinaitsolution.telesoin.domain.securite.Preuve;
import ca.vinaitsolution.telesoin.domain.securite.Qualification;
import ca.vinaitsolution.telesoin.domain.securite.RapportPostEvenement;
import ca.vinaitsolution.telesoin.domain.securite.RegleDeDetection;
import ca.vinaitsolution.telesoin.domain.securite.RenseignementsVises;
import ca.vinaitsolution.telesoin.domain.securite.RubriqueDuSignalement;
import ca.vinaitsolution.telesoin.domain.securite.RubriquesDuSignalement;
import ca.vinaitsolution.telesoin.domain.securite.Signalement;
import ca.vinaitsolution.telesoin.domain.securite.Signature;
import ca.vinaitsolution.telesoin.domain.securite.SuitesDeLEvenement;
import ca.vinaitsolution.telesoin.domain.securite.SujetObserve;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Entités du registre des événements de sécurité (FONC-S08, migration 046).
 *
 * <p>Regroupées parce qu'elles ne se lisent qu'ensemble : un événement et ses suites forment un tout.
 * Aucune n'a de colonne modifiable — le registre est en ajout seul, et un déclencheur PostgreSQL le
 * garantit aussi contre une requête de maintenance.
 */
public final class RegistreDeSecuriteJpa {

    private static final int TEXTE = 4000;

    private RegistreDeSecuriteJpa() {
    }

    @Entity(name = "EvenementSecuriteJpa")
    @Table(name = "evenement_securite")
    public static class EvenementSecuriteJpa {
        @Id
        @Column(name = "identifiant", updatable = false)
        private UUID identifiant;
        @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
        private String etablissement;
        @Column(name = "titre", length = 200, nullable = false, updatable = false)
        private String titre;
        @Column(name = "prise_de_connaissance", nullable = false, updatable = false)
        private Instant priseDeConnaissance;
        @Column(name = "detection", updatable = false)
        private UUID detection;
        @Column(name = "ouvert_par", length = 128, nullable = false, updatable = false)
        private String ouvertPar;
        @Column(name = "ouvert_a", nullable = false, updatable = false)
        private Instant ouvertA;

        protected EvenementSecuriteJpa() {
        }

        EvenementSecuriteJpa(EvenementDeSecurite evenement) {
            Ouverture ouverture = evenement.ouverture();
            this.identifiant = evenement.identifiant();
            this.etablissement = evenement.etablissement().code();
            this.titre = ouverture.titre();
            this.priseDeConnaissance = ouverture.priseDeConnaissance();
            this.detection = ouverture.detection();
            this.ouvertPar = ouverture.signature().auteur();
            this.ouvertA = ouverture.signature().a();
        }

        UUID identifiant() {
            return identifiant;
        }

        EvenementDeSecurite versDomaine(SuitesDeLEvenement suites) {
            return new EvenementDeSecurite(identifiant, new IdentifiantEtablissement(etablissement),
                    new Ouverture(titre, priseDeConnaissance, detection, new Signature(ouvertPar, ouvertA)), suites);
        }
    }

    @Entity(name = "SignalementSecuriteJpa")
    @Table(name = "signalement_evenement_securite")
    public static class SignalementSecuriteJpa {
        @Id
        @Column(name = "evenement", updatable = false)
        private UUID evenement;
        @Column(name = "renseignements_vises", length = TEXTE, updatable = false)
        private String renseignementsVises;
        @Column(name = "raison_si_inconnus", length = TEXTE, updatable = false)
        private String raisonSiInconnus;
        @Column(name = "circonstances", length = TEXTE, nullable = false, updatable = false)
        private String circonstances;
        @Column(name = "cause", length = TEXTE, updatable = false)
        private String cause;
        @Column(name = "survenu_du", nullable = false, updatable = false)
        private LocalDate survenuDu;
        @Column(name = "survenu_au", updatable = false)
        private LocalDate survenuAu;
        @Column(name = "periode_approximative", nullable = false, updatable = false)
        private boolean periodeApproximative;
        @Column(name = "personnes", nullable = false, updatable = false)
        private int personnes;
        @Column(name = "personnes_au_quebec", nullable = false, updatable = false)
        private int personnesAuQuebec;
        @Column(name = "nombres_approximatifs", nullable = false, updatable = false)
        private boolean nombresApproximatifs;
        @Column(name = "signale_par", length = 128, nullable = false, updatable = false)
        private String signalePar;
        @Column(name = "signale_a", nullable = false, updatable = false)
        private Instant signaleA;

        protected SignalementSecuriteJpa() {
        }

        SignalementSecuriteJpa(UUID evenement, Signalement signalement) {
            RubriquesDuSignalement rubriques = signalement.rubriques();
            this.evenement = evenement;
            this.renseignementsVises = rubriques.renseignements().description();
            this.raisonSiInconnus = rubriques.renseignements().raisonSiInconnus();
            this.circonstances = rubriques.circonstances().description();
            this.cause = rubriques.circonstances().cause();
            this.survenuDu = rubriques.periode().du();
            this.survenuAu = rubriques.periode().au();
            this.periodeApproximative = rubriques.periode().approximative();
            this.personnes = rubriques.personnes().nombre();
            this.personnesAuQuebec = rubriques.personnes().dontAuQuebec();
            this.nombresApproximatifs = rubriques.personnes().approximatifs();
            this.signalePar = signalement.signature().auteur();
            this.signaleA = signalement.signature().a();
        }

        UUID evenement() {
            return evenement;
        }

        Signalement versDomaine() {
            return new Signalement(new RubriquesDuSignalement(
                    new RenseignementsVises(renseignementsVises, raisonSiInconnus),
                    new Circonstances(circonstances, cause),
                    new PeriodeDeSurvenance(survenuDu, survenuAu, periodeApproximative),
                    new PersonnesConcernees(personnes, personnesAuQuebec, nombresApproximatifs)),
                    new Signature(signalePar, signaleA));
        }
    }

    /** Une ligne par inscription, quelle que soit sa nature; les colonnes propres à une nature restent nulles ailleurs. */
    @Entity(name = "InscriptionSecuriteJpa")
    @Table(name = "inscription_evenement_securite")
    public static class InscriptionSecuriteJpa {
        @Id
        @Column(name = "identifiant", updatable = false)
        private UUID identifiant;
        @Column(name = "evenement", nullable = false, updatable = false)
        private UUID evenement;
        @Column(name = "nature", length = 16, nullable = false, updatable = false)
        private String nature;
        @Column(name = "texte", length = TEXTE, nullable = false, updatable = false)
        private String texte;
        @Column(name = "precision_inscription", length = TEXTE, updatable = false)
        private String precision;
        @Column(name = "date_mesure", updatable = false)
        private LocalDate dateMesure;
        @Column(name = "mesure_visee", updatable = false)
        private UUID mesureVisee;
        @Column(name = "inscrite_par", length = 128, nullable = false, updatable = false)
        private String inscritePar;
        @Column(name = "inscrite_a", nullable = false, updatable = false)
        private Instant inscriteA;

        protected InscriptionSecuriteJpa() {
        }

        InscriptionSecuriteJpa(UUID evenement, InscriptionAuRegistre inscription) {
            this.identifiant = inscription.identifiant();
            this.evenement = evenement;
            this.inscritePar = inscription.signature().auteur();
            this.inscriteA = inscription.signature().a();
            switch (inscription) {
                case MesureDeSecurite mesure -> remplir("MESURE", mesure.description(), mesure.echeance().etat().name(),
                        mesure.echeance().date());
                case CompteRenduDeMesure compteRendu -> {
                    remplir("COMPTE_RENDU", compteRendu.texte(), null, null);
                    this.mesureVisee = compteRendu.mesure();
                }
                case Preuve preuve -> remplir("PREUVE", preuve.description(), preuve.conservation(), null);
                case Complement complement -> remplir("COMPLEMENT", complement.texte(), complement.rubrique().name(), null);
                case Observation observation -> remplir("OBSERVATION", observation.texte(), null, null);
            }
        }

        private void remplir(String nature, String texte, String precision, LocalDate date) {
            this.nature = nature;
            this.texte = texte;
            this.precision = precision;
            this.dateMesure = date;
        }

        UUID evenement() {
            return evenement;
        }

        InscriptionAuRegistre versDomaine() {
            Signature signature = new Signature(inscritePar, inscriteA);
            return switch (nature) {
                case "MESURE" -> new MesureDeSecurite(identifiant, texte,
                        new EcheanceDeMesure(EtatDeLaMesure.valueOf(precision), dateMesure), signature);
                case "COMPTE_RENDU" -> new CompteRenduDeMesure(identifiant, mesureVisee, texte, signature);
                case "PREUVE" -> new Preuve(identifiant, texte, precision, signature);
                case "COMPLEMENT" -> new Complement(identifiant, RubriqueDuSignalement.valueOf(precision), texte, signature);
                default -> new Observation(identifiant, texte, signature);
            };
        }
    }

    @Entity(name = "RapportSecuriteJpa")
    @Table(name = "rapport_evenement_securite")
    public static class RapportSecuriteJpa {
        @Id
        @Column(name = "evenement", updatable = false)
        private UUID evenement;
        @Column(name = "causes", length = TEXTE, nullable = false, updatable = false)
        private String causes;
        @Column(name = "actions", length = TEXTE, nullable = false, updatable = false)
        private String actions;
        @Column(name = "mesures_de_prevention", length = TEXTE, nullable = false, updatable = false)
        private String mesuresDePrevention;
        @Column(name = "produit_par", length = 128, nullable = false, updatable = false)
        private String produitPar;
        @Column(name = "produit_a", nullable = false, updatable = false)
        private Instant produitA;

        protected RapportSecuriteJpa() {
        }

        RapportSecuriteJpa(UUID evenement, RapportPostEvenement rapport) {
            this.evenement = evenement;
            this.causes = rapport.causes();
            this.actions = rapport.actions();
            this.mesuresDePrevention = rapport.mesuresDePrevention();
            this.produitPar = rapport.signature().auteur();
            this.produitA = rapport.signature().a();
        }

        UUID evenement() {
            return evenement;
        }

        RapportPostEvenement versDomaine() {
            return new RapportPostEvenement(causes, actions, mesuresDePrevention, new Signature(produitPar, produitA));
        }
    }

    @Entity(name = "DetectionSecuriteJpa")
    @Table(name = "detection_securite")
    public static class DetectionSecuriteJpa {
        @Id
        @Column(name = "identifiant", updatable = false)
        private UUID identifiant;
        @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
        private String etablissement;
        @Column(name = "regle", length = 32, nullable = false, updatable = false)
        private String regle;
        @Column(name = "sujet", length = 128, nullable = false, updatable = false)
        private String sujet;
        @Column(name = "occurrences", nullable = false, updatable = false)
        private int occurrences;
        @Column(name = "premiere", nullable = false, updatable = false)
        private Instant premiere;
        @Column(name = "derniere", nullable = false, updatable = false)
        private Instant derniere;
        @Column(name = "seuil", nullable = false, updatable = false)
        private int seuil;
        @Column(name = "fenetre_minutes", nullable = false, updatable = false)
        private int fenetreMinutes;
        @Column(name = "releve_a", nullable = false, updatable = false)
        private Instant releveA;

        protected DetectionSecuriteJpa() {
        }

        DetectionSecuriteJpa(Detection detection) {
            Constat constat = detection.constat();
            this.identifiant = detection.identifiant();
            this.etablissement = detection.etablissement().code();
            this.regle = constat.sujet().regle().name();
            this.sujet = constat.sujet().sujet();
            this.occurrences = constat.decompte().nombre();
            this.premiere = constat.decompte().premiere();
            this.derniere = constat.decompte().derniere();
            this.seuil = constat.critere().seuil();
            this.fenetreMinutes = (int) constat.critere().fenetre().toMinutes();
            this.releveA = constat.releveA();
        }

        UUID identifiant() {
            return identifiant;
        }

        Detection versDomaine(Qualification qualification) {
            return new Detection(identifiant, new IdentifiantEtablissement(etablissement), new Constat(
                    new SujetObserve(RegleDeDetection.valueOf(regle), sujet), new Decompte(occurrences, premiere, derniere),
                    new CritereDeDetection(seuil, Duration.ofMinutes(fenetreMinutes)), releveA), qualification);
        }
    }

    @Entity(name = "QualificationSecuriteJpa")
    @Table(name = "qualification_detection_securite")
    public static class QualificationSecuriteJpa {
        @Id
        @Column(name = "detection", updatable = false)
        private UUID detection;
        @Column(name = "decision", length = 16, nullable = false, updatable = false)
        private String decision;
        @Column(name = "motif", length = TEXTE, nullable = false, updatable = false)
        private String motif;
        @Column(name = "evenement", updatable = false)
        private UUID evenement;
        @Column(name = "qualifiee_par", length = 128, nullable = false, updatable = false)
        private String qualifieePar;
        @Column(name = "qualifiee_a", nullable = false, updatable = false)
        private Instant qualifieeA;

        protected QualificationSecuriteJpa() {
        }

        QualificationSecuriteJpa(UUID detection, Qualification qualification) {
            this.detection = detection;
            this.decision = qualification.decision().name();
            this.motif = qualification.motif();
            this.evenement = qualification.evenement();
            this.qualifieePar = qualification.signature().auteur();
            this.qualifieeA = qualification.signature().a();
        }

        UUID detection() {
            return detection;
        }

        Qualification versDomaine() {
            return new Qualification(DecisionDeQualification.valueOf(decision), motif, evenement,
                    new Signature(qualifieePar, qualifieeA));
        }
    }
}
