package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.plan.PlansOuvertsAuxPartenaires;
import ca.vinaitsolution.telesoin.application.plan.PlansOuvertsAuxPartenaires.PlanLu;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires;
import ca.vinaitsolution.telesoin.domain.plan.ElementDuPlan;
import ca.vinaitsolution.telesoin.domain.plan.Responsable;
import ca.vinaitsolution.telesoin.domain.plan.VersionDuPlan;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import java.util.Optional;
import java.util.UUID;

/**
 * Adaptateur du port {@link PlansPourLesPartenaires} (addenda 1, Q18; ADR-0178), tenu à la racine de composition : le
 * module « partenaires » ne requiert pas le dossier de santé, ni l'inverse. Si le dossier de santé n'est pas actif
 * dans l'établissement, aucun plan n'est connu des partenaires. Seuls des identifiants et des textes passent.
 */
public class PlansDuDossierPourLesPartenaires implements PlansPourLesPartenaires {

    static final CleDeModule DOSSIER_SANTE = new CleDeModule("dossier-sante");

    private final PlansOuvertsAuxPartenaires plans;
    private final GardeDesModules garde;

    public PlansDuDossierPourLesPartenaires(PlansOuvertsAuxPartenaires plans, GardeDesModules garde) {
        this.plans = plans;
        this.garde = garde;
    }

    @Override
    public Optional<PlanDecrit> aGerer(ContexteAutorisation contexte, IdentifiantUsager usager, UUID plan) {
        return actif(contexte) ? plans.aGerer(contexte, usager, plan).map(PlansDuDossierPourLesPartenaires::decrit)
                : Optional.empty();
    }

    @Override
    public Optional<PlanDecrit> aConsulter(ContexteAutorisation contexte, IdentifiantUsager usager, UUID plan) {
        return actif(contexte) ? plans.aConsulter(contexte, usager, plan).map(PlansDuDossierPourLesPartenaires::decrit)
                : Optional.empty();
    }

    @Override
    public boolean plansLisibles(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return actif(contexte) && plans.plansLisibles(contexte, usager);
    }

    @Override
    public Optional<PlanDecrit> decrit(ContexteAutorisation contexte, IdentifiantUsager usager, UUID plan) {
        return actif(contexte) ? plans.pourLePortail(contexte, usager, plan).map(PlansDuDossierPourLesPartenaires::decrit)
                : Optional.empty();
    }

    @Override
    public Optional<ContenuDuPlan> enVigueur(ContexteAutorisation contexte, IdentifiantUsager usager, UUID plan) {
        if (!actif(contexte)) {
            return Optional.empty();
        }
        return plans.pourLePortail(contexte, usager, plan).flatMap(lu -> lu.plan().enVigueurAu(lu.aujourdhui())
                .map(version -> contenu(lu, version)));
    }

    private boolean actif(ContexteAutorisation contexte) {
        return garde.estActif(contexte, DOSSIER_SANTE);
    }

    static PlanDecrit decrit(PlanLu lu) {
        return new PlanDecrit(lu.plan().identifiant(), lu.plan().usager(), lu.type().libelle(),
                lu.plan().entete().designation().titre(), lu.type().caracteres().estIntersectoriel());
    }

    static ContenuDuPlan contenu(PlanLu lu, VersionDuPlan version) {
        return new ContenuDuPlan(decrit(lu), version.numero(), version.enVigueurLe(),
                version.elements().stream().map(PlansDuDossierPourLesPartenaires::element).toList());
    }

    private static ElementDuContenu element(ElementDuPlan element) {
        return new ElementDuContenu(element.cle(), element.intention().problematique(), element.intention().objectif(),
                element.intention().moyens(), new Porteurs(element.responsables().stream().map(Responsable::enClair)
                        .toList(), element.responsables().stream()
                        .filter(responsable -> responsable.nature() == Responsable.Nature.PARTENAIRE)
                        .map(Responsable::libelle).toList()),
                new Avancement(element.suivi().echeance(), element.suivi().etat().enClair(),
                        element.suivi().resultats().attendu()));
    }
}
