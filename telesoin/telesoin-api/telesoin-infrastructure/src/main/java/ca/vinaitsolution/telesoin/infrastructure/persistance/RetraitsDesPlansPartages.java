package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partenaire.AccesAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.PartenaireAuPlan;
import org.springframework.stereotype.Component;

/**
 * Les retraits des nominations et des accès aux plans partagés (addenda 1, Q18; ADR-0178, Liquibase 222; ADR-0229) :
 * chacun s'inscrit une fois. Ce qui est retiré est d'abord verrouillé, puis le retrait cherché : de deux retraits
 * simultanés, le second attend le premier, le voit et n'écrit rien — sans heurter la clé primaire, donc sans refus
 * journalisé. {@link DepotPlansPartagesJpa} retire par ici; les transactions sont les siennes.
 */
@Component
class RetraitsDesPlansPartages {

    private final NominationsAuxPlansRepository nominations;
    private final RetraitsDeNominationsAuxPlansRepository retraitsDeNominations;
    private final AccesAuxPlansRepository acces;
    private final RetraitsDAccesAuxPlansRepository retraitsDAcces;

    RetraitsDesPlansPartages(NominationsAuxPlansRepository nominations,
                             RetraitsDeNominationsAuxPlansRepository retraitsDeNominations,
                             AccesAuxPlansRepository acces, RetraitsDAccesAuxPlansRepository retraitsDAcces) {
        this.nominations = nominations;
        this.retraitsDeNominations = retraitsDeNominations;
        this.acces = acces;
        this.retraitsDAcces = retraitsDAcces;
    }

    /** Inscrit le retrait de la nomination; faux si elle l'était déjà. */
    boolean retirer(PartenaireAuPlan retiree) {
        nominations.verrouiller(retiree.etablissement().code(), retiree.identifiant());
        if (retraitsDeNominations.existsById(retiree.identifiant())) {
            return false;
        }
        retraitsDeNominations.saveAndFlush(RetraitDePartenaireAuPlanJpa.de(retiree));
        return true;
    }

    /** Inscrit le retrait de l'accès; faux s'il l'était déjà. */
    boolean retirer(AccesAuPlan retire) {
        acces.verrouiller(retire.etablissement().code(), retire.identifiant());
        if (retraitsDAcces.existsById(retire.identifiant())) {
            return false;
        }
        retraitsDAcces.saveAndFlush(RetraitDAccesAuPlanJpa.de(retire));
        return true;
    }
}
