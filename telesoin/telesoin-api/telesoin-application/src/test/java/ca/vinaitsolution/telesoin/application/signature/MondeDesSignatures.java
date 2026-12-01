package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.application.donnees.Horodatage;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FormulairesEnrichisEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PlansDInterventionEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.RolesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.SignatureElectroniqueDEssai;
import ca.vinaitsolution.telesoin.application.doubles.SignaturePersonnelleDEssai;
import ca.vinaitsolution.telesoin.application.doubles.SignaturesPersonnellesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.SignaturesEnMemoire;
import ca.vinaitsolution.telesoin.application.identite.ChargementDesRoles;
import ca.vinaitsolution.telesoin.application.plan.VersionsDePlanSignables;
import ca.vinaitsolution.telesoin.domain.intervention.AddendaDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole;
import ca.vinaitsolution.telesoin.domain.identite.RoleDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.RolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plan.ElementDuPlan;
import ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.Responsable;
import ca.vinaitsolution.telesoin.domain.plan.VersionDuPlan;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Un établissement, ses rôles, un usager, une version de plan et deux fiches, en mémoire (ADR-0041) :
 * l'autrice des documents, un superviseur qui tient le rôle personnalisé « SUPERVISION », une cheffe du
 * pilotage clinique et une administratrice. Partagé par les essais et les scénarios BDD de l'application.
 */
public final class MondeDesSignatures {

    public static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    public static final IdentifiantEtablissement AILLEURS = IdentifiantEtablissement.abitibiTemiscamingue();
    public static final Instant MAINTENANT = Instant.parse("2026-11-19T15:00:00Z");
    public static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    public static final LocalDate AUJOURD_HUI = LocalDate.of(2026, 11, 19);
    public static final String SUPERVISION = "SUPERVISION";

    public static final ContexteAutorisation AUTRICE = new ContexteAutorisation("inf.tremblay", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));
    public static final ContexteAutorisation SUPERVISEUR = new ContexteAutorisation("sup.roy", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));
    public static final ContexteAutorisation CHEFFE = new ContexteAutorisation("chef.cote", ICI, Set.of(),
            Set.of(Role.ROLE_TS_PILOTAGE));
    public static final ContexteAutorisation ADMINISTRATRICE = new ContexteAutorisation("admin.gagnon", ICI,
            Set.of(), Set.of(Role.ROLE_TS_ADMINISTRATION));
    public static final ContexteAutorisation INSCRIPTION = new ContexteAutorisation("ins.lavoie", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INSCRIPTION));
    public static final ContexteAutorisation VOISINE = new ContexteAutorisation("inf.abitibi", AILLEURS, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));

    public final SignaturesEnMemoire signatures = new SignaturesEnMemoire();
    public final PlansDInterventionEnMemoire plans = new PlansDInterventionEnMemoire();
    public final DepotsEnMemoire.Questionnaires questionnaires = new DepotsEnMemoire.Questionnaires();
    public final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    public final DepotsEnMemoire.Interventions interventions = new DepotsEnMemoire.Interventions();
    public final RolesEnMemoire roles = new RolesEnMemoire();
    public final FormulairesEnrichisEnMemoire.Profils profils = new FormulairesEnrichisEnMemoire.Profils();
    public final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    /** Territoires, points de service et équipes : une étape du circuit peut être confiée à une équipe (ADR-0173). */
    public final DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
    public final SignerLesDocuments signer;
    /** Le fournisseur tiers d'essai; un établissement absent de {@link #fournisseurs} scelle en interne. */
    public final SignatureElectroniqueDEssai tiers;
    public final Map<IdentifiantEtablissement, String> fournisseurs = new HashMap<>();
    /** La signature personnelle exigée, par établissement (ADR-0126); absent : aucune. */
    public final Map<IdentifiantEtablissement, ReglageDeSignaturePersonnelle> personnelles = new HashMap<>();
    public final SignaturesPersonnellesEnMemoire preuvesPersonnelles = new SignaturesPersonnellesEnMemoire();
    public final SignaturePersonnelleDEssai enPersonne;
    public final SignerEnPersonne signerEnPersonne;
    public final RecevoirLesEvenementsDeSignature evenements;
    public final FileDesSignatures file;
    public final ConfigurerLesSignatures configurer;
    public final IdentifiantUsager usager;
    public final UUID plan = UUID.randomUUID();
    public final UUID fiche = UUID.randomUUID();
    public final UUID ficheDeLUsager = UUID.randomUUID();
    public NoteIntervention note;
    public AddendaDeNote addenda;
    private final List<IdentifiantRole> superviseurs = new ArrayList<>();

    public MondeDesSignatures() {
        Clock horloge = Clock.fixed(MAINTENANT, FUSEAU);
        AtomicLong compteur = new AtomicLong();
        Horodatage horodatage = new Horodatage(horloge, () -> new UUID(0x5, compteur.incrementAndGet()),
                etablissement -> horloge);
        ChargementDesRoles chargement = new ChargementDesRoles(modeles(), roles, UUID::randomUUID, horloge);
        semerLesRoles();
        PortesDesSignatures portes = new PortesDesSignatures(signatures, signatures,
                new SourcesDeDocuments(List.of(new VersionsDePlanSignables(plans, referentiels.consultation()),
                        new FichesDeFormulaireSignables(questionnaires), NotesDInterventionSignables.notes(interventions),
                        NotesDInterventionSignables.addenda(interventions))),
                new QualitesDesIntervenants(chargement, roles, profils, referentiels.consultation(),
                        new EquipesDesSignataires(organisation)), usagers,
                PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), horloge), horodatage);
        tiers = new SignatureElectroniqueDEssai(horloge);
        enPersonne = new SignaturePersonnelleDEssai(horloge, tiers);
        SignaturesPersonnelles registre = new SignaturesPersonnelles(List.of(enPersonne),
                etablissement -> Optional.ofNullable(personnelles.get(etablissement)));
        ScellementDesSignatures scellement = new ScellementDesSignatures(new FournisseursDeSignatureElectronique(
                List.of(new SignatureAuthentifieeInterne(horloge), tiers),
                etablissement -> fournisseurs.getOrDefault(etablissement, SignatureAuthentifieeInterne.FOURNISSEUR)),
                signatures, Runnable::run, registre, preuvesPersonnelles);
        signer = new SignerLesDocuments(portes, scellement);
        signerEnPersonne = new SignerEnPersonne(signer, registre, preuvesPersonnelles, scellement, portes);
        evenements = new RecevoirLesEvenementsDeSignature(preuvesPersonnelles, preuvesPersonnelles, Runnable::run);
        file = new FileDesSignatures(portes);
        configurer = new ConfigurerLesSignatures(portes);
        usager = inscrire(ICI);
        ProfilUtilisateur julie = ProfilUtilisateur.parDefaut("inf.tremblay", ICI);
        julie.decrire("Julie Tremblay", new IdentifiantValeur(referentiels.profession(ICI, "INFIRMIERE")), null,
                MAINTENANT);
        profils.enregistrer(julie);
        documenter();
    }

    static List<ModeleDeRole> modeles() {
        return List.of(ModeleDeRole.de(Role.ROLE_TS_INTERVENANT, "Intervenant", true, "x.y.z"),
                ModeleDeRole.de(Role.ROLE_TS_PILOTAGE, "Pilotage clinique", true, "x.y.z"),
                ModeleDeRole.de(Role.ROLE_TS_ADMINISTRATION, "Administration de l'établissement", true, "x.y.z"),
                ModeleDeRole.de(Role.ROLE_TS_INSCRIPTION, "Inscription", true, "x.y.z"));
    }

    private void semerLesRoles() {
        List<RoleDEtablissement> semes = new ArrayList<>(RolesDEtablissement.semer(ICI, modeles(), UUID::randomUUID)
                .roles());
        IdentifiantRole supervision = new IdentifiantRole(UUID.randomUUID());
        semes.add(new RoleDEtablissement(supervision, ICI, SUPERVISION, "Supervision clinique",
                new TreeSet<>(Set.of("x.y.z")), true, null, true));
        semes.add(new RoleDEtablissement(new IdentifiantRole(UUID.randomUUID()), ICI, "ANCIEN", "Rôle retiré",
                new TreeSet<>(), false, null, false));
        roles.enregistrer(RolesDEtablissement.de(ICI, semes), SignatureDeVersion.plateforme(MAINTENANT));
        roles.attribuer(ICI, "sup.roy", supervision, SignatureDeVersion.plateforme(MAINTENANT));
        superviseurs.add(supervision);
    }

    private IdentifiantUsager inscrire(IdentifiantEtablissement etablissement) {
        Usager inscrit = Usager.inscrire(etablissement, new Usager.Identite(
                new NumeroAssuranceMaladie("TREL48531216"), "Gagnon", "Paul", LocalDate.of(1940, 1, 1), null, null),
                SourceUsager.SAISIE_MANUELLE, MAINTENANT, "essai");
        usagers.enregistrer(inscrit);
        return inscrit.identifiant();
    }

    private void documenter() {
        ElementDuPlan element = new ElementDuPlan(UUID.randomUUID(), new ElementDuPlan.Intention("Plaie au talon",
                Optional.empty(), "Plaie refermée", "Pansement aux deux jours"),
                List.of(new Responsable(Responsable.Nature.INTERVENANT, "inf.tremblay", "Julie Tremblay"),
                        new Responsable(Responsable.Nature.PARTENAIRE, null, "Pharmacie du quartier")),
                new ElementDuPlan.Suivi(Optional.of(AUJOURD_HUI.plusMonths(1)), null, EtatDeLElement.ACTIF,
                        Optional.empty()));
        plans.ouvrir(PlanDIntervention.reconstituer(new PlanDIntervention.EnteteDuPlan(plan, ICI, usager,
                new PlanDIntervention.Designation(new IdentifiantValeur(typeDePlan("PTI")), "PTI", Optional.empty())),
                List.of(new VersionDuPlan(1, new VersionDuPlan.Enregistrement(AUJOURD_HUI, "inf.tremblay", MAINTENANT),
                        Optional.empty(), List.of(element)))));
        questionnaires.versions.add(new VersionQuestionnaire("EVAL-PLAIE", 1, "Évaluation de plaie",
                List.of(Question.ouiNon("ODEUR", "Odeur ?", true)), List.of(), MAINTENANT, Destination.INTERVENANT));
        questionnaires.versions.add(new VersionQuestionnaire("MPOC", 1, "Symptômes MPOC",
                List.of(Question.ouiNon("TOUX", "Toux ?", true)), List.of(), MAINTENANT, Destination.USAGER));
        questionnaires.enregistrerReponse(new ReponseQuestionnaire(fiche, usager, ICI, "EVAL-PLAIE", 1, MAINTENANT,
                "inf.tremblay", ModeCollecte.SAISIE_INTERVENANT, Map.of("ODEUR", "NON")));
        note = NoteIntervention.consigner(usager, ICI, new IdentifiantValeur(UUID.randomUUID()), "Visite : plaie propre",
                java.time.Duration.ofMinutes(30), null, "inf.tremblay", MAINTENANT, MAINTENANT);
        interventions.consigner(note);
        addenda = note.completer("Rappel : pansement refait le soir", "inf.tremblay", MAINTENANT.plusSeconds(3600));
        interventions.ajouterAddenda(addenda);
        questionnaires.enregistrerReponse(new ReponseQuestionnaire(ficheDeLUsager, usager, ICI, "MPOC", 1, MAINTENANT,
                "usager.gagnon", ModeCollecte.SAISIE_USAGER, Map.of("TOUX", "OUI")));
    }

    /** L'identifiant, au référentiel de l'établissement, d'un type de plan (PTI, PI, PSI…) : la déclinaison (ADR-0173). */
    public UUID typeDePlan(String code) {
        return referentiels.valeur(ICI, ca.vinaitsolution.telesoin.domain.plan.TypeDePlan.REFERENTIEL, code);
    }

    /** L'identifiant de document de la première version du plan. */
    public String versionDuPlan() {
        return VersionsDePlanSignables.identifiant(plan, 1);
    }

    public SignerLesDocuments.Designation duPlan() {
        return new SignerLesDocuments.Designation("version-de-plan", versionDuPlan());
    }

    public SignerLesDocuments.Designation deLaFiche() {
        return new SignerLesDocuments.Designation("fiche-de-formulaire", fiche.toString());
    }

    /** Publie une règle pour ce type, en vigueur aujourd'hui. */
    public void regle(String type, String cosignataire, String approbateur) {
        configurer.publier(ADMINISTRATRICE, new ConfigurerLesSignatures.NouvelleRegle(type, AUJOURD_HUI, true,
                cosignataire, approbateur, "Règle d'essai"));
    }

    /** L'établissement exige la signature personnelle chez le fournisseur d'essai, au niveau renforcé (ADR-0126). */
    public void exigerLaSignaturePersonnelle() {
        personnelles.put(ICI, new ReglageDeSignaturePersonnelle(SignaturePersonnelleDEssai.FOURNISSEUR,
                ca.vinaitsolution.telesoin.domain.signature.NiveauDeSignature.RENFORCE, SignaturePersonnelleDEssai.ORIGINE));
    }

    /** Une autre personne du rôle « SUPERVISION » (circuit à plusieurs signatures par étape, ADR-0173). */
    public ContexteAutorisation superviseur(String compte) {
        roles.attribuer(ICI, compte, superviseurs.get(0), SignatureDeVersion.plateforme(MAINTENANT));
        return new ContexteAutorisation(compte, ICI, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT));
    }

    /** Une équipe active de l'établissement et ses membres; rend son identifiant (étape confiée à une équipe). */
    public String equipe(String libelle, String... membres) {
        organisation.enregistrerTerritoire(new Territoire("CAP", ICI, "Capitale", true));
        organisation.enregistrerPointDeService(new PointDeService("CLSC-1", ICI, "CAP", "CLSC de la Haute-Ville",
                "1 rue", Optional.empty(), Set.of(), true));
        UUID identifiant = UUID.randomUUID();
        organisation.enregistrerEquipe(Equipe.constituer(new IdentifiantEquipe(identifiant), ICI, "CLSC-1", libelle,
                Set.of(membres)));
        return identifiant.toString();
    }

    /** Révise le plan : sa version 2, du même auteur; la version 1 est dès lors remplacée (ADR-0173). */
    public void reviser() {
        PlanDIntervention actuel = plans.parIdentifiant(ICI, plan).orElseThrow();
        plans.ajouterVersion(actuel, new VersionDuPlan(2, new VersionDuPlan.Enregistrement(AUJOURD_HUI, "inf.tremblay",
                MAINTENANT.plusSeconds(60)), Optional.of("Objectif révisé"), actuel.versions().get(0).elements()));
    }

    /** L'identifiant de document de la deuxième version du plan. */
    public SignerLesDocuments.Designation duPlanRevise() {
        return new SignerLesDocuments.Designation("version-de-plan", VersionsDePlanSignables.identifiant(plan, 2));
    }

    /** Retire au superviseur son rôle « SUPERVISION ». */
    public void retirerLaSupervision() {
        roles.retirer(ICI, "sup.roy", superviseurs.get(0), SignatureDeVersion.plateforme(MAINTENANT));
    }
}
