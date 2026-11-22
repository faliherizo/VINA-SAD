package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.application.espaceusager.SaisirMesureParUsager;
import ca.vinaitsolution.telesoin.application.exercice.AdministrerLaConsignation;
import ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation;
import ca.vinaitsolution.telesoin.application.exercice.TypesDUnReferentiel;
import ca.vinaitsolution.telesoin.application.intervention.DocumenterUneIntervention;
import ca.vinaitsolution.telesoin.application.mesure.EnregistrerMesureRecue;
import ca.vinaitsolution.telesoin.application.mesure.ParametresConsignables;
import ca.vinaitsolution.telesoin.application.plan.AccesAuxPlans;
import ca.vinaitsolution.telesoin.application.plan.CiblerLesTypesDePlan;
import ca.vinaitsolution.telesoin.application.plan.RedigerLesPlansDIntervention;
import ca.vinaitsolution.telesoin.application.plan.SaisieDesPlans;
import ca.vinaitsolution.telesoin.application.plan.TypesDePlanProposes;
import ca.vinaitsolution.telesoin.application.questionnaire.DimensionsDeCiblage;
import ca.vinaitsolution.telesoin.application.questionnaire.FormulairesConsignables;
import ca.vinaitsolution.telesoin.application.questionnaire.RemplirUnFormulaire;
import ca.vinaitsolution.telesoin.application.questionnaire.SituationsDeSaisie;
import ca.vinaitsolution.telesoin.application.sante.ProblemesPourLesPlans;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.SituationDeSaisie;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Banc d'essai de la consignation par champ d'exercice (US-421, ADR-0039 et ADR-0056) : un
 * établissement, une usagère suivie, une infirmière, une travailleuse sociale, l'administration, le pilotage
 * clinique, et les cas d'utilisation — notes, formulaires, plans d'intervention, mesures, ciblage des types de
 * plan — branchés sur les mêmes registres en mémoire. Partagé par les essais unitaires et les scénarios BDD.
 */
public final class ConsignationDEssai {

    public static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    public static final Instant MAINTENANT = Instant.parse("2026-11-19T12:00:00Z");
    public static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    public static final String GRILLE = "GRILLE-CHUTE";

    public final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    public final DepotsEnMemoire.Interventions interventions = new DepotsEnMemoire.Interventions();
    public final DepotsEnMemoire.Episodes episodes = new DepotsEnMemoire.Episodes();
    public final DepotsEnMemoire.Questionnaires formulaires = new DepotsEnMemoire.Questionnaires();
    public final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    public final DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes();
    public final ConsignationEnMemoire.Regles regles = new ConsignationEnMemoire.Regles();
    public final ConsignationEnMemoire.Champs champs = new ConsignationEnMemoire.Champs();
    public final ConsignationEnMemoire.Corrections corrections = new ConsignationEnMemoire.Corrections();
    public final ConsignationEnMemoire.Ciblages ciblages = new ConsignationEnMemoire.Ciblages();
    public final PlansDInterventionEnMemoire plans = new PlansDInterventionEnMemoire();
    public final DepotsEnMemoire.Mesures mesures = new DepotsEnMemoire.Mesures();
    public final DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
    public final ReglesDeConsignation consignation = ReglesDeConsignation.depuis(regles, champs);
    /** La situation de rédaction que lit le ciblage; inconnue tant qu'un essai ne la fixe pas. */
    public final AtomicReference<SituationDeSaisie> situation = new AtomicReference<>(SituationDeSaisie.inconnue());

    public final AdministrerLaConsignation administrer = new AdministrerLaConsignation(
            new AdministrerLaConsignation.Ports(regles, champs, comptes), referentiels.consultation(), List.of(
                    new TypesDUnReferentiel(NatureDeConsignation.TYPE_DE_NOTE, "type-d-intervention",
                            referentiels.consultation()),
                    new FormulairesConsignables(formulaires, HORLOGE),
                    new TypesDUnReferentiel(NatureDeConsignation.TYPE_DE_PLAN, TypeDePlan.REFERENTIEL,
                            referentiels.consultation()),
                    new ParametresConsignables()), HORLOGE);
    public final DocumenterUneIntervention documenter = new DocumenterUneIntervention(
            new DocumenterUneIntervention.Sources(interventions, episodes, referentiels.consultation()),
            new DocumenterUneIntervention.Regles(consignation, etablissement -> Duration.ofHours(24)),
            PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE), HORLOGE);
    public final RemplirUnFormulaire remplir = new RemplirUnFormulaire(
            new RemplirUnFormulaire.Sources(formulaires, usagers, SituationsDeSaisie.INCONNUE, etablissement -> HORLOGE),
            new RemplirUnFormulaire.Consignation(consignation, corrections), HORLOGE);

    public final RedigerLesPlansDIntervention rediger = redaction();
    public final CiblerLesTypesDePlan cibler = new CiblerLesTypesDePlan(ciblages, referentiels.consultation(),
            new DimensionsDeCiblage(referentiels.consultation(), organisation), HORLOGE);
    public final SaisirMesureParUsager saisirUneMesure = new SaisirMesureParUsager(new EnregistrerMesureRecue(mesures,
            new DepotsEnMemoire.MesuresAttendues(), new DepotsEnMemoire.Alertes(), episodes,
            new DepotsEnMemoire.Protocoles(), HORLOGE, formulaires),
            PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE), consignation, HORLOGE);

    public final Usager rita = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"),
            "Tremblay", "Rita", LocalDate.of(1948, 5, 31), null, null), SourceUsager.SAISIE_MANUELLE,
            MAINTENANT.minus(Duration.ofDays(30)), "inscription");

    public final ContexteAutorisation administration = contexte("admin.essai", Role.ROLE_TS_ADMINISTRATION);
    public final ContexteAutorisation infirmiere = contexte("inf.essai", Role.ROLE_TS_INTERVENANT);
    public final ContexteAutorisation travailleuseSociale = contexte("ts.essai", Role.ROLE_TS_INTERVENANT);
    public final ContexteAutorisation pilotage = contexte("pilote.essai", Role.ROLE_TS_PILOTAGE);

    public ConsignationDEssai() {
        usagers.enregistrer(rita);
        episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(rita.identifiant(), ICI, "MPOC-STD", 1, null),
                MAINTENANT.minus(Duration.ofDays(10)), "pilote.clinique"));
        for (String compte : List.of("inf.essai", "ts.essai")) {
            comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(compte, compte, ICI, compte,
                    Set.of(Role.ROLE_TS_INTERVENANT), "empreinte", false), MAINTENANT));
        }
        formulaires.versions.add(new VersionQuestionnaire(GRILLE, 1, "Grille de risque de chute",
                List.of(Question.ouiNon("CHUTE", "Chute depuis la dernière visite?", true)), List.of(),
                Instant.EPOCH, Destination.INTERVENANT));
    }

    private RedigerLesPlansDIntervention redaction() {
        AtomicLong compteur = new AtomicLong();
        return new RedigerLesPlansDIntervention(new AccesAuxPlans.Dependances(plans, usagers,
                new ProblemesPourLesPlans(new DepotsEnMemoire.Problemes()), referentiels.consultation()),
                new RedigerLesPlansDIntervention.Annuaires(organisation, comptes),
                new RedigerLesPlansDIntervention.Sources(HORLOGE, () -> new UUID(0xD3, compteur.incrementAndGet())),
                new RedigerLesPlansDIntervention.Encadrement(PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(),
                        HORLOGE), new TypesDePlanProposes(consignation, ciblages,
                        (contexte, usager, declare) -> situation.get())));
    }

    private static ContexteAutorisation contexte(String qui, Role role) {
        return new ContexteAutorisation(qui, ICI, Set.of(), EnumSet.of(role));
    }

    public UUID profession(String code) {
        return referentiels.valeur(ICI, ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION, code);
    }

    public UUID typeDeNote(String code) {
        return referentiels.typeDIntervention(ICI, code);
    }

    /** L'infirmière détient « INFIRMIERE », la travailleuse sociale « TRAVAILLEUR_SOCIAL ». */
    public ConsignationDEssai avecLesChampsAttribues() {
        administrer.attribuer(administration, "inf.essai", profession("INFIRMIERE"));
        administrer.attribuer(administration, "ts.essai", profession("TRAVAILLEUR_SOCIAL"));
        return this;
    }

    public void reserverLeType(String code, String champ, boolean motifExige) {
        administrer.definir(administration, new AdministrerLaConsignation.Definition(NatureDeConsignation.TYPE_DE_NOTE,
                typeDeNote(code).toString(), champ == null ? Set.of() : Set.of(profession(champ)), motifExige));
    }

    public void reserverLeFormulaire(String code, String champ, boolean motifExige) {
        administrer.definir(administration, new AdministrerLaConsignation.Definition(
                NatureDeConsignation.FICHE_DE_FORMULAIRE, code, Set.of(profession(champ)), motifExige));
    }

    public UUID typeDePlan(String code) {
        return referentiels.valeur(ICI, TypeDePlan.REFERENTIEL, code);
    }

    /** Réserve un type de plan, ou un paramètre mesuré, à un champ d'exercice (ADR-0056). */
    public void reserver(NatureDeConsignation nature, String reference, String champ) {
        administrer.definir(administration, new AdministrerLaConsignation.Definition(nature, reference,
                Set.of(profession(champ)), true));
    }

    /** Ouvre un plan d'un type pour Rita, avec un seul élément actif. */
    public UUID ouvrirUnPlan(ContexteAutorisation qui, String type, String contexteDIntervention) {
        return rediger.ouvrir(qui, rita.identifiant(), new RedigerLesPlansDIntervention.Ouverture(typeDePlan(type),
                "Plan de Rita", null, contenu(null), contexteDIntervention));
    }

    /** Révise un plan en reconduisant son premier élément. */
    public int reviserLePlan(ContexteAutorisation qui, UUID plan) {
        UUID cle = plans.parIdentifiant(ICI, plan).orElseThrow().derniere().elements().get(0).cle();
        return rediger.reviser(qui, rita.identifiant(), plan, new RedigerLesPlansDIntervention.Revision(1,
                contenu(cle)));
    }

    private static SaisieDesPlans.Contenu contenu(UUID cle) {
        return new SaisieDesPlans.Contenu(MAINTENANT.atZone(ZoneOffset.UTC).toLocalDate(), cle == null ? null
                : "Réévaluation", List.of(new SaisieDesPlans.SaisieDElement(cle, new SaisieDesPlans.SaisieDIntention(
                "Risque de chute", null, "Aucune chute", "Barres d'appui"), List.of(), new SaisieDesPlans.SaisieDeSuivi(
                null, null, cle == null ? null : "Aucune chute", cle == null ? EtatDeLElement.ACTIF
                : EtatDeLElement.ATTEINT, null))));
    }

    /** Saisit une glycémie pour Rita. */
    public void saisirUneGlycemie(ContexteAutorisation qui) {
        saisirUneMesure.executer(qui, new SaisirMesureParUsager.Commande(rita.identifiant(), Parametre.GLYCEMIE,
                new BigDecimal("6.2"), MAINTENANT));
    }

    /** La situation de rédaction : profession déclarée et contexte d'intervention. */
    public void situer(String profession, String contexteDIntervention) {
        situation.set(new SituationDeSaisie(Optional.ofNullable(profession), Set.of(), Set.of(), Set.of(),
                Optional.empty(), Optional.ofNullable(contexteDIntervention)));
    }

    public String consigner(ContexteAutorisation qui, String type, Instant realiseeA) {
        return documenter.consigner(qui, new DocumenterUneIntervention.CommandeNote(rita.identifiant(),
                typeDeNote(type), "Appel de suivi : saturation stable.", 15, null, realiseeA));
    }

    /** Une note consignée au titre du service offert de ce code (critère 3.6). */
    public String consignerAuService(ContexteAutorisation qui, String type, String service, Instant realiseeA) {
        return documenter.consigner(qui, new DocumenterUneIntervention.CommandeNote(rita.identifiant(),
                typeDeNote(type), "Pansement refait.", 20, null, realiseeA,
                referentiels.valeur(ICI, NoteIntervention.REFERENTIEL_DU_SERVICE, service)));
    }
}
