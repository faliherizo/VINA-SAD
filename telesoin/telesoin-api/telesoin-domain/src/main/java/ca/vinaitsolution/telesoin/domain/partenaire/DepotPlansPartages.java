package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Les partenaires nommés aux plans, leurs accès en lecture et les lectures qu'ils en font (addenda 1, Q18;
 * ADR-0178), en ajout seul : un retrait s'ajoute, rien ne se réécrit.
 */
public interface DepotPlansPartages {

    /** Ce que les plans d'un usager portent de ses partenaires : nominations, accès et lectures, retraits compris. */
    record DeLUsager(List<PartenaireAuPlan> nominations, List<AccesAuPlan> acces,
                     List<ConsultationDuPlanPartage> consultations) {

        public DeLUsager {
            nominations = List.copyOf(nominations);
            acces = List.copyOf(acces);
            consultations = List.copyOf(consultations);
        }
    }

    void nommer(PartenaireAuPlan nomination);

    /** Inscrit le retrait de la nomination; faux si elle l'était déjà, et rien n'est alors écrit. */
    boolean retirer(PartenaireAuPlan retiree);

    void accorder(AccesAuPlan acces);

    /** Inscrit le retrait de l'accès; faux s'il l'était déjà, et rien n'est alors écrit. */
    boolean retirer(AccesAuPlan retire);

    void consigner(ConsultationDuPlanPartage consultation);

    Optional<PartenaireAuPlan> nomination(ContexteAutorisation contexte, UUID identifiant);

    Optional<AccesAuPlan> acces(ContexteAutorisation contexte, UUID identifiant);

    /** Les nominations à ce plan, retirées comprises, des plus anciennes aux plus récentes. */
    List<PartenaireAuPlan> nominationsDuPlan(ContexteAutorisation contexte, UUID plan);

    /** Les accès à ce plan, retirés et échus compris, des plus anciens aux plus récents. */
    List<AccesAuPlan> accesDuPlan(ContexteAutorisation contexte, UUID plan);

    /** Les accès accordés à ce partenaire, sur tous les plans, des plus anciens aux plus récents. */
    List<AccesAuPlan> accesDuPartenaire(ContexteAutorisation contexte, UUID partenaire);

    /** Tout ce que les plans de cet usager portent de leurs partenaires, pour la chronologie et l'export du dossier. */
    DeLUsager deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager);

    /** Les lectures de ce plan par les partenaires, des plus récentes aux plus anciennes. */
    List<ConsultationDuPlanPartage> consultationsDuPlan(ContexteAutorisation contexte, UUID plan);
}
