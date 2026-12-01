package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.AccesAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.ConsultationDuPlanPartage;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPlansPartages;
import ca.vinaitsolution.telesoin.domain.partenaire.PartenaireAuPlan;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/** Les partenaires nommés aux plans, leurs accès et leurs lectures, en mémoire (ADR-0178), au contrat du dépôt JDBC. */
public final class PlansPartagesEnMemoire implements DepotPlansPartages {

    private final Map<UUID, PartenaireAuPlan> nominations = new LinkedHashMap<>();
    private final Map<UUID, AccesAuPlan> acces = new LinkedHashMap<>();
    private final Map<UUID, ConsultationDuPlanPartage> consultations = new LinkedHashMap<>();

    @Override
    public void nommer(PartenaireAuPlan nomination) {
        nominations.put(nomination.identifiant(), nomination);
    }

    @Override
    public boolean retirer(PartenaireAuPlan retiree) {
        PartenaireAuPlan lue = nominations.get(retiree.identifiant());
        if (lue == null || !lue.estActive()) {
            return false;
        }
        nominations.put(retiree.identifiant(), retiree);
        return true;
    }

    @Override
    public void accorder(AccesAuPlan ouvert) {
        acces.put(ouvert.identifiant(), ouvert);
    }

    @Override
    public boolean retirer(AccesAuPlan retire) {
        AccesAuPlan lu = acces.get(retire.identifiant());
        if (lu == null || !lu.estActif()) {
            return false;
        }
        acces.put(retire.identifiant(), retire);
        return true;
    }

    @Override
    public void consigner(ConsultationDuPlanPartage consultation) {
        consultations.put(consultation.identifiant(), consultation);
    }

    @Override
    public Optional<PartenaireAuPlan> nomination(ContexteAutorisation contexte, UUID identifiant) {
        return Optional.ofNullable(nominations.get(identifiant))
                .filter(lue -> lue.etablissement().equals(contexte.etablissement()));
    }

    @Override
    public Optional<AccesAuPlan> acces(ContexteAutorisation contexte, UUID identifiant) {
        return Optional.ofNullable(acces.get(identifiant))
                .filter(lu -> lu.etablissement().equals(contexte.etablissement()));
    }

    @Override
    public List<PartenaireAuPlan> nominationsDuPlan(ContexteAutorisation contexte, UUID plan) {
        return nominations(contexte, nomination -> nomination.vise().plan().equals(plan));
    }

    @Override
    public List<AccesAuPlan> accesDuPlan(ContexteAutorisation contexte, UUID plan) {
        return acces(contexte, ouvert -> ouvert.vise().plan().equals(plan));
    }

    @Override
    public List<AccesAuPlan> accesDuPartenaire(ContexteAutorisation contexte, UUID partenaire) {
        return acces(contexte, ouvert -> ouvert.partenaire().equals(partenaire));
    }

    @Override
    public DeLUsager deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return new DeLUsager(nominations(contexte, nomination -> nomination.vise().usager().equals(usager)),
                acces(contexte, ouvert -> ouvert.vise().usager().equals(usager)),
                consultations(contexte, lue -> lue.vise().usager().equals(usager)));
    }

    @Override
    public List<ConsultationDuPlanPartage> consultationsDuPlan(ContexteAutorisation contexte, UUID plan) {
        return consultations(contexte, lue -> lue.vise().plan().equals(plan));
    }

    private List<PartenaireAuPlan> nominations(ContexteAutorisation contexte, Predicate<PartenaireAuPlan> filtre) {
        return nominations.values().stream().filter(lue -> lue.etablissement().equals(contexte.etablissement()))
                .filter(filtre).sorted(Comparator.comparing((PartenaireAuPlan lue) -> lue.nomination().le())
                        .thenComparing(PartenaireAuPlan::identifiant)).toList();
    }

    private List<AccesAuPlan> acces(ContexteAutorisation contexte, Predicate<AccesAuPlan> filtre) {
        return acces.values().stream().filter(lu -> lu.etablissement().equals(contexte.etablissement()))
                .filter(filtre).sorted(Comparator.comparing((AccesAuPlan lu) -> lu.accord().le())
                        .thenComparing(AccesAuPlan::identifiant)).toList();
    }

    private List<ConsultationDuPlanPartage> consultations(ContexteAutorisation contexte,
                                                          Predicate<ConsultationDuPlanPartage> filtre) {
        return consultations.values().stream().filter(lue -> lue.etablissement().equals(contexte.etablissement()))
                .filter(filtre).sorted(Comparator.comparing(ConsultationDuPlanPartage::le).reversed()
                        .thenComparing(ConsultationDuPlanPartage::identifiant)).toList();
    }
}
