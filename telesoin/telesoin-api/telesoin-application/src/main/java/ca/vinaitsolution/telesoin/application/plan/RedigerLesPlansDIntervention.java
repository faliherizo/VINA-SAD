package ca.vinaitsolution.telesoin.application.plan;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueDemandeDOrigine;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueOption;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueResponsablesPossibles;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueTypePropose;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plan.DemandesDOrigine;
import ca.vinaitsolution.telesoin.domain.plan.LectureDesGabaritsDePlan;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.plan.VersionDuPlan;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Rédiger les plans d'intervention d'un usager (critère 4.2 du Devis, ADR-0030) : ouvrir un plan avec sa
 * première version, puis le réviser en ajoutant des versions.
 *
 * <p>L'auteur et l'instant viennent de la session et de l'horloge, jamais de la saisie. Les responsables
 * nommés se vérifient dans l'établissement — un compte actif, une équipe active — et leur nom est
 * conservé tel qu'on le lit au moment de la version; un responsable déjà nommé dans la version
 * précédente se reconduit tel quel, même si son compte a été désactivé depuis.
 *
 * <p>Le type de plan est soumis à sa règle de consignation (critère 4.1) à l'ouverture et à chaque révision,
 * et à son ciblage (critère 4.9) à l'ouverture ({@link TypesDePlanProposes}, ADR-0056).
 */
public class RedigerLesPlansDIntervention {

    private static final String REDIGER = "dossier-sante.plans.rediger";

    private final AccesAuxPlans acces;
    private final SaisieDesPlans saisie;
    private final TypesDePlanProposes proposes;
    private final CadresDesPlans cadres;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    /**
     * Les annuaires où se vérifie ce qu'un plan nomme : ses responsables, et la demande de services d'où il découle
     * (ADR-0124).
     */
    public record Annuaires(DepotOrganisation organisation, DepotComptes comptes, DemandesDOrigine demandes) {

        /** Sans demandes de services lisibles : un plan ne peut alors découler d'aucune. */
        public Annuaires(DepotOrganisation organisation, DepotComptes comptes) {
            this(organisation, comptes, DemandesDOrigine.AUCUNE);
        }
    }

    /** L'horloge et la source d'identifiants, injectées pour que les essais soient déterministes. */
    public record Sources(Clock horloge, Supplier<UUID> identifiants) {
    }

    /**
     * La portée d'équipe, ce qui décide des types proposés et les gabarits que les types suivent (ADR-0142), regroupés
     * pour garder un constructeur court.
     */
    public record Encadrement(PorteeDuDossier portee, TypesDePlanProposes proposes, LectureDesGabaritsDePlan gabarits) {

        /** Sans gabarit : chaque type reste en forme libre. */
        public Encadrement(PorteeDuDossier portee, TypesDePlanProposes proposes) {
            this(portee, proposes, LectureDesGabaritsDePlan.AUCUN);
        }
    }

    /** Sans règle de consignation ni ciblage : la permission seule décide, comme avant ADR-0056. */
    public RedigerLesPlansDIntervention(AccesAuxPlans.Dependances dependances, PorteeDuDossier portee,
                                        Annuaires annuaires, Sources sources) {
        this(dependances, annuaires, sources, new Encadrement(portee, TypesDePlanProposes.SANS_REGLE));
    }

    public RedigerLesPlansDIntervention(AccesAuxPlans.Dependances dependances, Annuaires annuaires, Sources sources,
                                        Encadrement encadrement) {
        CalendrierDesEtablissements calendrier = etablissement -> sources.horloge();
        this.acces = new AccesAuxPlans(dependances, encadrement.portee(), calendrier);
        this.saisie = new SaisieDesPlans(acces, annuaires, sources.identifiants());
        this.proposes = encadrement.proposes();
        this.cadres = new CadresDesPlans(encadrement.gabarits());
        this.horloge = sources.horloge();
        this.identifiants = sources.identifiants();
    }

    /**
     * Ouvrir un plan.
     *
     * @param type                  identifiant d'une valeur active du référentiel « type-de-plan »
     * @param demandeDeService      demande de services d'où le plan découle, facultative : une demande de cet usager
     *                              que la personne peut lire (ADR-0124)
     * @param contexteDIntervention code du référentiel « contexte-d-intervention » que la personne déclare, ou
     *                              {@code null} (critère 4.9)
     */
    public record Ouverture(UUID type, String titre, UUID demandeDeService, SaisieDesPlans.Contenu contenu,
                            String contexteDIntervention) {

        /** Une ouverture sans contexte d'intervention déclaré. */
        public Ouverture(UUID type, String titre, UUID demandeDeService, SaisieDesPlans.Contenu contenu) {
            this(type, titre, demandeDeService, contenu, null);
        }
    }

    /** Réviser un plan : la version sur laquelle la personne a travaillé, et le nouveau contenu complet. */
    public record Revision(int versionLue, SaisieDesPlans.Contenu contenu) {
    }

    /** Équipes actives et intervenants de l'établissement qu'un élément du plan peut nommer. */
    public VueResponsablesPossibles responsables(ContexteAutorisation contexte) {
        contexte.exigerPermission("dossier-sante.plans.rediger", Role.ROLE_TS_INTERVENANT);
        Annuaires annuaires = saisie.annuaires();
        List<VueOption> equipes = annuaires.organisation().equipes(contexte, null).stream()
                .filter(Equipe::estActive)
                .map(equipe -> new VueOption(equipe.identifiant().valeur().toString(), equipe.libelle()))
                .toList();
        List<VueOption> intervenants = annuaires.comptes().deLEtablissement(contexte, contexte.etablissement())
                .stream()
                .filter(compte -> compte.estActif() && compte.roles().stream().anyMatch(Role::consommeUneLicenceDIntervenant))
                .map(compte -> new VueOption(compte.identifiant(), compte.nomAffichage()))
                .sorted(Comparator.comparing(VueOption::libelle))
                .toList();
        return new VueResponsablesPossibles(equipes, intervenants);
    }

    /**
     * Les types actifs qu'une ouverture pourrait viser pour cet usager, chacun proposé ou non, avec la raison
     * en clair (critères 4.1 et 4.9) : l'écran ne propose que les premiers et explique les autres.
     */
    @Journalise(ActeJournalise.CONSULTER_LES_TYPES_DE_PLAN_PROPOSES)
    public List<VueTypePropose> typesProposes(ContexteAutorisation contexte, IdentifiantUsager usager,
                                              String contexteDIntervention) {
        exigerLaRedaction(contexte, usager);
        LectureDesPlans lecture = acces.lectureDesTypes(contexte);
        List<TypeDePlan> actifs = acces.types(contexte).valeurs().stream()
                .map(TypeDePlan::depuis).filter(TypeDePlan::estActif).toList();
        return proposes.examiner(contexte, usager, contexteDIntervention, actifs).stream()
                .map(examen -> new VueTypePropose(lecture.type(examen.type()), examen.estPropose(), examen.motifs()))
                .toList();
    }

    /**
     * Les demandes de services de l'usager d'où un plan peut découler : celles que la personne peut lire, les plus
     * récentes d'abord (critère 4.2, ADR-0124).
     */
    @Journalise(ActeJournalise.CONSULTER_LES_DEMANDES_D_ORIGINE_POSSIBLES)
    public List<VueDemandeDOrigine> demandesPossibles(ContexteAutorisation contexte, IdentifiantUsager usager) {
        exigerLaRedaction(contexte, usager);
        return saisie.annuaires().demandes().deLUsager(contexte, usager).stream()
                .filter(demande -> demande.concerne(usager))
                .map(VueDemandeDOrigine::de)
                .toList();
    }

    @Journalise(ActeJournalise.OUVRIR_UN_PLAN_D_INTERVENTION)
    public UUID ouvrir(ContexteAutorisation contexte, IdentifiantUsager usager, Ouverture ouverture) {
        exigerLaRedaction(contexte, usager);
        TypeDePlan type = TypeDePlan.depuis(acces.referentiels().exigerActive(contexte.etablissement(),
                TypeDePlan.REFERENTIEL, ouverture.type()));
        proposes.exigerALOuverture(contexte, usager, ouverture.contexteDIntervention(), type);
        Optional<UUID> demande = Optional.ofNullable(ouverture.demandeDeService())
                .map(choisie -> exigerLaDemandeDOrigine(contexte, usager, choisie));
        PlanDIntervention.EnteteDuPlan entete = new PlanDIntervention.EnteteDuPlan(identifiants.get(),
                contexte.etablissement(), usager, new PlanDIntervention.Designation(type.id(), ouverture.titre(),
                        demande));
        PlanDIntervention plan = PlanDIntervention.ouvrir(entete, cadres.pourOuvrir(contexte.etablissement(), type),
                saisie.contenu(contexte, usager, Optional.empty(), ouverture.contenu()), auteur(contexte));
        acces.depot().ouvrir(plan);
        return plan.identifiant();
    }

    /** Ajoute une version au plan et rend son numéro. */
    @Journalise(ActeJournalise.REVISER_UN_PLAN_D_INTERVENTION)
    public int reviser(ContexteAutorisation contexte, IdentifiantUsager usager, UUID identifiant, Revision revision) {
        exigerLaRedaction(contexte, usager);
        PlanDIntervention plan = acces.plan(contexte, usager, identifiant);
        TypeDePlan type = TypeDePlan.depuis(acces.types(contexte).valeur(plan.entete().designation().type()));
        proposes.exigerALaRedaction(contexte, type);
        VersionDuPlan version = plan.reviser(cadres.duPlan(contexte.etablissement(), type, plan),
                revision.versionLue(),
                saisie.contenu(contexte, usager, Optional.of(plan.derniere()), revision.contenu()), auteur(contexte));
        acces.depot().ajouterVersion(plan, version);
        return version.numero();
    }

    /**
     * Le gabarit que suivra un plan de ce type ouvert maintenant, pour que l'écran en rende les rubriques
     * (ADR-0142); aucun pour un type en forme libre.
     */
    public VuesDesGabarits.VueGabaritApplicable gabaritApplicable(ContexteAutorisation contexte, UUID type) {
        contexte.exigerPermission(REDIGER, Role.ROLE_TS_INTERVENANT);
        TypeDePlan retenu = TypeDePlan.depuis(acces.referentiels().exigerActive(contexte.etablissement(),
                TypeDePlan.REFERENTIEL, type));
        return new VuesDesGabarits.VueGabaritApplicable(cadres.pourOuvrir(contexte.etablissement(), retenu).gabarit()
                .map(VuesDesGabarits.VueGabarit::de).orElse(null));
    }

    /**
     * La demande choisie existe dans l'établissement, la personne peut la lire, et c'est une demande de cet usager :
     * un identifiant saisi à la main ne rattache pas un plan à la demande d'un autre.
     */
    private UUID exigerLaDemandeDOrigine(ContexteAutorisation contexte, IdentifiantUsager usager, UUID choisie) {
        DemandesDOrigine.DemandeDOrigine demande = saisie.annuaires().demandes().lisible(contexte, choisie)
                .orElseThrow(() -> new RegleMetierViolee("refus.application.plan.demande-choisie-introuvable",
                        "La demande de services choisie est introuvable dans votre établissement ou hors de votre "
                        + "portée : choisissez-la parmi les demandes de l'usager."));
        if (!demande.concerne(usager)) {
            throw new RegleMetierViolee("refus.application.plan.demande-choisie-autre-usager",
                    "La demande de services choisie concerne un autre usager : un plan ne découle que d'une demande "
                    + "de son propre usager.");
        }
        return demande.identifiant();
    }

    private PlanDIntervention.Auteur auteur(ContexteAutorisation contexte) {
        return new PlanDIntervention.Auteur(contexte.identifiantUtilisateur(), horloge.instant());
    }

    private void exigerLaRedaction(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission("dossier-sante.plans.rediger", Role.ROLE_TS_INTERVENANT);
        acces.exigerLUsager(contexte, REDIGER, usager);
    }
}
