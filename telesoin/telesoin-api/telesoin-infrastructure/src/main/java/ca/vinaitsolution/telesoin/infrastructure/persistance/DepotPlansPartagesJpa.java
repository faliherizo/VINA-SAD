package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.AccesAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.ConsultationDuPlanPartage;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPlansPartages;
import ca.vinaitsolution.telesoin.domain.partenaire.PartenaireAuPlan;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Partenaires nommés aux plans, accès en lecture seule et lectures depuis le portail (addenda 1, Q18; ADR-0178,
 * Liquibase 222; ADR-0229), en ajout seul : un retrait s'inscrit une fois dans sa table, à clé primaire, et rien ne se
 * réécrit.
 */
@Repository
public class DepotPlansPartagesJpa implements DepotPlansPartages {

    private final NominationsAuxPlansRepository nominations;
    private final AccesAuxPlansRepository acces;
    private final RetraitsDesPlansPartages retraits;
    private final ConsultationsDesPlansPartagesRepository consultations;

    public DepotPlansPartagesJpa(NominationsAuxPlansRepository nominations, AccesAuxPlansRepository acces,
                                 RetraitsDesPlansPartages retraits,
                                 ConsultationsDesPlansPartagesRepository consultations) {
        this.nominations = nominations;
        this.acces = acces;
        this.retraits = retraits;
        this.consultations = consultations;
    }

    @Override
    @Transactional
    public void nommer(PartenaireAuPlan nomination) {
        nominations.saveAndFlush(PartenaireAuPlanJpa.de(nomination));
    }

    @Override
    @Transactional
    public boolean retirer(PartenaireAuPlan retiree) {
        return retraits.retirer(retiree);
    }

    @Override
    @Transactional
    public void accorder(AccesAuPlan accorde) {
        acces.saveAndFlush(AccesAuPlanJpa.de(accorde));
    }

    @Override
    @Transactional
    public boolean retirer(AccesAuPlan retire) {
        return retraits.retirer(retire);
    }

    @Override
    @Transactional
    public void consigner(ConsultationDuPlanPartage consultation) {
        consultations.saveAndFlush(ConsultationDuPlanPartageJpa.de(consultation));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PartenaireAuPlan> nomination(ContexteAutorisation contexte, UUID identifiant) {
        return nominations.nomination(contexte.etablissement().code(), identifiant).stream().findFirst()
                .map(DepotPlansPartagesJpa::nomination);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AccesAuPlan> acces(ContexteAutorisation contexte, UUID identifiant) {
        return acces.acces(contexte.etablissement().code(), identifiant).stream().findFirst()
                .map(DepotPlansPartagesJpa::acces);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PartenaireAuPlan> nominationsDuPlan(ContexteAutorisation contexte, UUID plan) {
        return nominations.duPlan(contexte.etablissement().code(), plan).stream()
                .map(DepotPlansPartagesJpa::nomination).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccesAuPlan> accesDuPlan(ContexteAutorisation contexte, UUID plan) {
        return acces.duPlan(contexte.etablissement().code(), plan).stream().map(DepotPlansPartagesJpa::acces).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccesAuPlan> accesDuPartenaire(ContexteAutorisation contexte, UUID partenaire) {
        return acces.duPartenaire(contexte.etablissement().code(), partenaire).stream()
                .map(DepotPlansPartagesJpa::acces).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public DeLUsager deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        String etablissement = contexte.etablissement().code();
        return new DeLUsager(
                nominations.deLUsager(etablissement, usager.valeur()).stream()
                        .map(DepotPlansPartagesJpa::nomination).toList(),
                acces.deLUsager(etablissement, usager.valeur()).stream().map(DepotPlansPartagesJpa::acces).toList(),
                consultations.findByEtablissementAndUsagerOrderByConsulteLeDescIdentifiantAsc(etablissement,
                        usager.valeur()).stream().map(ConsultationDuPlanPartageJpa::versDomaine).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConsultationDuPlanPartage> consultationsDuPlan(ContexteAutorisation contexte, UUID plan) {
        return consultations.findByEtablissementAndPlanOrderByConsulteLeDescIdentifiantAsc(
                contexte.etablissement().code(), plan).stream().map(ConsultationDuPlanPartageJpa::versDomaine)
                .toList();
    }

    private static PartenaireAuPlan nomination(NominationsAuxPlansRepository.NominationLue lue) {
        return lue.nomination().versDomaine(lue.retrait());
    }

    private static AccesAuPlan acces(AccesAuxPlansRepository.AccesLu lu) {
        return lu.acces().versDomaine(lu.retrait());
    }
}
