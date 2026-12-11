package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partenaire.AccesAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPlansPartages;
import ca.vinaitsolution.telesoin.domain.partenaire.EtatDeLAccesAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.ModificationAAviser;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDAvis;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Un plan partagé avec le partenaire dont une nouvelle version est entrée en vigueur après qu'on lui en a ouvert la
 * lecture (addenda 1, Q18; critère 8.6; US-617, ADR-0218). Seuls comptent ses accès en vigueur, sur un usager qui
 * admet le partage avec les partenaires; le plan se lit par le port des plans, qui n'en livre que la version en
 * vigueur. L'avis désigne l'accès au plan, par lequel le portail le lit.
 */
public class AvisDesPlansPartages implements SourceDesAvis {

    private final DepotPlansPartages depot;
    private final PlansPourLesPartenaires plans;

    public AvisDesPlansPartages(DepotPlansPartages depot, PlansPourLesPartenaires plans) {
        this.depot = depot;
        this.plans = plans;
    }

    @Override
    public List<ModificationAAviser> modifications(ContexteAutorisation contexte, SuiviDuPartenaire suivi) {
        LocalDate aujourdhui = LocalDate.now(suivi.horloge());
        return depot.accesDuPartenaire(contexte, suivi.partenaire()).stream()
                .filter(acces -> acces.etatAu(aujourdhui) == EtatDeLAccesAuPlan.EN_VIGUEUR)
                .filter(acces -> suivi.partageAdmis().test(acces.vise().usager()))
                .flatMap(acces -> versionPosterieure(contexte, suivi, acces).stream()).toList();
    }

    private Optional<ModificationAAviser> versionPosterieure(ContexteAutorisation contexte, SuiviDuPartenaire suivi,
                                                             AccesAuPlan acces) {
        return plans.enVigueur(contexte, acces.vise().usager(), acces.vise().plan())
                .map(contenu -> contenu.enVigueurLe().atStartOfDay(suivi.horloge().getZone()).toInstant())
                .filter(enVigueur -> enVigueur.isAfter(acces.accord().le()))
                .map(enVigueur -> new ModificationAAviser(NatureDAvis.PLAN_PARTAGE_MODIFIE, acces.partenaire(),
                        acces.identifiant(), enVigueur));
    }
}
