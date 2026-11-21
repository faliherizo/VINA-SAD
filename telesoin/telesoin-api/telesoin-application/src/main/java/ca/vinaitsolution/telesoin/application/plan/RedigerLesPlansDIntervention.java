package ca.vinaitsolution.telesoin.application.plan;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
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
import ca.vinaitsolution.telesoin.domain.partage.Role;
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
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    /** Les annuaires où se vérifient les responsables nommés. */
    public record Annuaires(DepotOrganisation organisation, DepotComptes comptes) {
    }

    /** L'horloge et la source d'identifiants, injectées pour que les essais soient déterministes. */
    public record Sources(Clock horloge, Supplier<UUID> identifiants) {
    }

    /** La portée d'équipe et ce qui décide des types proposés, regroupées pour garder un constructeur court. */
    public record Encadrement(PorteeDuDossier portee, TypesDePlanProposes proposes) {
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
        this.horloge = sources.horloge();
        this.identifiants = sources.identifiants();
    }

    /**
     * Ouvrir un plan.
     *
     * @param type                  identifiant d'une valeur active du référentiel « type-de-plan »
     * @param demandeDeService      demande de services d'où le plan découle (lot C), identifiant opaque facultatif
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

    @Journalise(ActeJournalise.OUVRIR_UN_PLAN_D_INTERVENTION)
    public UUID ouvrir(ContexteAutorisation contexte, IdentifiantUsager usager, Ouverture ouverture) {
        exigerLaRedaction(contexte, usager);
        TypeDePlan type = TypeDePlan.depuis(acces.referentiels().exigerActive(contexte.etablissement(),
                TypeDePlan.REFERENTIEL, ouverture.type()));
        proposes.exigerALOuverture(contexte, usager, ouverture.contexteDIntervention(), type);
        PlanDIntervention.EnteteDuPlan entete = new PlanDIntervention.EnteteDuPlan(identifiants.get(),
                contexte.etablissement(), usager, new PlanDIntervention.Designation(type.id(), ouverture.titre(),
                        Optional.ofNullable(ouverture.demandeDeService())));
        PlanDIntervention plan = PlanDIntervention.ouvrir(entete, type,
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
        VersionDuPlan version = plan.reviser(type, revision.versionLue(),
                saisie.contenu(contexte, usager, Optional.of(plan.derniere()), revision.contenu()), auteur(contexte));
        acces.depot().ajouterVersion(plan, version);
        return version.numero();
    }

    private PlanDIntervention.Auteur auteur(ContexteAutorisation contexte) {
        return new PlanDIntervention.Auteur(contexte.identifiantUtilisateur(), horloge.instant());
    }

    private void exigerLaRedaction(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission("dossier-sante.plans.rediger", Role.ROLE_TS_INTERVENANT);
        acces.exigerLUsager(contexte, REDIGER, usager);
    }
}
