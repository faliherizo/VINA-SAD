package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.partenaire.AccesAuxPartenaires.AuPortail;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.VueElementPartage;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.VuePlanAuPortail;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.VuePlanPartage;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partenaire.AccesAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.ConsultationDuPlanPartage;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPlansPartages;
import ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.PartenaireAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.ContenuDuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.ElementDuContenu;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.PlanDecrit;
import ca.vinaitsolution.telesoin.domain.partenaire.PorteeDeLaLecture;
import ca.vinaitsolution.telesoin.domain.partenaire.RenseignementDuDossier;
import java.util.List;
import java.util.Optional;

/**
 * Au portail, les plans auxquels l'établissement a nommé le partenaire de la personne et ouvert l'accès (addenda 1,
 * Q18; critère 8.2; ADR-0178) — en lecture seule : ce cas d'utilisation n'a aucun geste d'écriture sur un plan, et
 * le portail aucune adresse qui en écrive.
 *
 * <p>Refus par défaut. Le plan ne se lit que si le type du partenaire ouvre la fonction « plans partagés »
 * (ADR-0141), dans ses conditions d'accès, sous un accès en vigueur — non retiré, date de fin non passée —, sur une
 * nomination active ouverte au compte de la personne, et tant que l'usager admet le partage avec les partenaires.
 * Hors de là, le plan est « introuvable », qu'il existe ou non. Seule la version en vigueur se lit, et de ses
 * éléments ceux que la portée de l'accès et les règles du type ouvrent; chaque lecture s'inscrit, et l'établissement
 * la voit avec le plan.
 */
public class LireLesPlansPartages {

    private final AccesAuxPartenaires acces;
    private final DepotPlansPartages depot;
    private final PlansPourLesPartenaires plans;

    public LireLesPlansPartages(SourcesDesPartenaires sources, DepotPlansPartages depot,
                                PlansPourLesPartenaires plans) {
        this.acces = new AccesAuxPartenaires(sources);
        this.depot = depot;
        this.plans = plans;
    }

    @Journalise(ActeJournalise.CONSULTER_LE_PORTAIL_PARTENAIRE)
    public List<VuePlanAuPortail> auPortail(ContexteAutorisation contexte) {
        AccesAuxPartenaires.exigerLePortail(contexte);
        AuPortail auPortail = acces.exigerLaFonction(contexte, FonctionDuPortail.PLANS_PARTAGES);
        RedactionDesPartenaires redaction = RedactionDesPartenaires.auPortail(acces, contexte, auPortail.regles());
        return depot.accesDuPartenaire(contexte, auPortail.partenaire().identifiant()).stream()
                .flatMap(ouvert -> nominationLisible(contexte, auPortail, ouvert).stream()
                        .flatMap(nomination -> plans.decrit(contexte, ouvert.vise().usager(), ouvert.vise().plan())
                                .map(decrit -> vue(redaction, auPortail, ouvert, nomination, decrit)).stream()))
                .toList();
    }

    @Journalise(ActeJournalise.CONSULTER_UN_PLAN_PARTAGE)
    public VuePlanPartage lire(ContexteAutorisation contexte, String accesAuPlan) {
        AccesAuxPartenaires.exigerLePortail(contexte);
        AuPortail auPortail = acces.exigerLaFonction(contexte, FonctionDuPortail.PLANS_PARTAGES);
        AccesAuPlan ouvert = depot.acces(contexte, AccesAuxPartenaires.cle(accesAuPlan, "Plan partagé"))
                .orElseThrow(LireLesPlansPartages::introuvable);
        PartenaireAuPlan nomination = nominationLisible(contexte, auPortail, ouvert)
                .orElseThrow(LireLesPlansPartages::introuvable);
        ContenuDuPlan contenu = plans.enVigueur(contexte, ouvert.vise().usager(), ouvert.vise().plan())
                .orElseThrow(LireLesPlansPartages::introuvable);
        boolean typeMontreLePlanComplet = auPortail.regles().montre(RenseignementDuDossier.PLAN_COMPLET);
        List<ElementDuContenu> lisibles = ouvert.elementsLisibles(contenu.elements(),
                auPortail.partenaire().fiche().nom(), typeMontreLePlanComplet);
        depot.consigner(new ConsultationDuPlanPartage(acces.nouvelIdentifiant(), contexte.etablissement(),
                ouvert.identifiant(), ouvert.vise(), contexte.identifiantUtilisateur(), acces.maintenant(contexte),
                contenu.version()));
        RedactionDesPartenaires redaction = RedactionDesPartenaires.auPortail(acces, contexte, auPortail.regles());
        return new VuePlanPartage(vue(redaction, auPortail, ouvert, nomination, contenu.plan()), contenu.version(),
                contenu.enVigueurLe(), lisibles.stream().map(LireLesPlansPartages::element).toList(),
                ouvert.porteeEffective(typeMontreLePlanComplet) == PorteeDeLaLecture.PLAN_COMPLET);
    }

    /** La nomination de l'accès, si l'accès est au partenaire de la personne et lisible par elle aujourd'hui. */
    private Optional<PartenaireAuPlan> nominationLisible(ContexteAutorisation contexte, AuPortail auPortail,
                                                         AccesAuPlan ouvert) {
        if (!ouvert.partenaire().equals(auPortail.partenaire().identifiant())) {
            return Optional.empty();
        }
        return depot.nomination(contexte, ouvert.nomination())
                .filter(nomination -> ouvert.lisiblePar(nomination, contexte.identifiantUtilisateur(),
                        acces.aujourdhui(contexte), acces.admetLePartage(contexte, ouvert.vise().usager())));
    }

    private static VuePlanAuPortail vue(RedactionDesPartenaires redaction, AuPortail auPortail, AccesAuPlan ouvert,
                                        PartenaireAuPlan nomination, PlanDecrit decrit) {
        boolean typeMontreLePlanComplet = auPortail.regles().montre(RenseignementDuDossier.PLAN_COMPLET);
        return new VuePlanAuPortail(ouvert.identifiant().toString(), redaction.nomAuPortail(decrit.usager(), true),
                decrit.type(), decrit.titre(), nomination.engagement().role(), ouvert.lecture().jusquAu(),
                ouvert.porteeEffective(typeMontreLePlanComplet).name());
    }

    private static VueElementPartage element(ElementDuContenu element) {
        return new VueElementPartage(element.problematique(), element.objectif(), element.moyens(),
                element.porteurs().responsables(), element.avancement().echeance().orElse(null),
                element.avancement().etat(), element.avancement().resultatAttendu().orElse(null));
    }

    private static RessourceIntrouvable introuvable() {
        return new RessourceIntrouvable("refus.application.partenaire.plan-partage-introuvable",
                "Plan partagé introuvable.");
    }
}
