package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Les plans tels que le module des plans les offrirait aux partenaires (ADR-0178) : un plan par identifiant, sa version
 * en vigueur s'il en a une. Les lectures de l'équipe exigent les permissions des plans, comme l'adaptateur réel, et
 * refusent sinon; celles du portail n'en exigent aucune.
 */
public final class PlansPourLesPartenairesDEssai implements PlansPourLesPartenaires {

    public static final String REDIGER = "dossier-sante.plans.rediger";
    public static final String CONSULTER = "dossier-sante.plans.consulter";

    private final Map<UUID, PlanDecrit> plans = new HashMap<>();
    private final Map<UUID, ContenuDuPlan> enVigueur = new HashMap<>();

    /** Ajoute un plan de cet usager, sans version en vigueur. */
    public PlanDecrit plan(IdentifiantUsager usager, String type, String titre, boolean admetDesPartenaires) {
        PlanDecrit decrit = new PlanDecrit(UUID.randomUUID(), usager, type, titre, admetDesPartenaires);
        plans.put(decrit.plan(), decrit);
        return decrit;
    }

    /** Met ces éléments en vigueur dans cette version du plan. */
    public void enVigueur(PlanDecrit plan, int version, List<ElementDuContenu> elements) {
        enVigueur(plan, version, elements, LocalDate.of(2027, 3, 1));
    }

    /** Met ces éléments en vigueur dans cette version du plan, à compter de ce jour. */
    public void enVigueur(PlanDecrit plan, int version, List<ElementDuContenu> elements, LocalDate le) {
        enVigueur.put(plan.plan(), new ContenuDuPlan(plan, version, le, elements));
    }

    @Override
    public Optional<PlanDecrit> aGerer(ContexteAutorisation contexte, IdentifiantUsager usager, UUID plan) {
        exiger(contexte, REDIGER);
        return decrit(contexte, usager, plan);
    }

    @Override
    public Optional<PlanDecrit> aConsulter(ContexteAutorisation contexte, IdentifiantUsager usager, UUID plan) {
        exiger(contexte, CONSULTER);
        return decrit(contexte, usager, plan);
    }

    @Override
    public boolean plansLisibles(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return contexte.possedePermission(CONSULTER);
    }

    @Override
    public Optional<PlanDecrit> decrit(ContexteAutorisation contexte, IdentifiantUsager usager, UUID plan) {
        return Optional.ofNullable(plans.get(plan)).filter(decrit -> decrit.usager().equals(usager));
    }

    @Override
    public Optional<ContenuDuPlan> enVigueur(ContexteAutorisation contexte, IdentifiantUsager usager, UUID plan) {
        return decrit(contexte, usager, plan).flatMap(decrit -> Optional.ofNullable(enVigueur.get(plan)));
    }

    private static void exiger(ContexteAutorisation contexte, String permission) {
        if (!contexte.possedePermission(permission)) {
            throw new AccesRefuse("Permission des plans absente : " + permission);
        }
    }
}
