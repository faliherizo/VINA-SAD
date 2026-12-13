package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.application.billetterie.BilletterieEnMemoire;
import ca.vinaitsolution.telesoin.domain.billetterie.Billetterie;
import ca.vinaitsolution.telesoin.domain.billetterie.SuiviDesBillets;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import org.junit.jupiter.api.DisplayName;

/** Le double en mémoire de la billetterie, soumis au contrat de la billetterie en base (ADR-0105). */
@DisplayName("Billetterie du soutien en mémoire — contrat (ADR-0105)")
class BilletterieEnMemoireContratTest extends ContratDeLaBilletterie {

    private final BilletterieEnMemoire billetterie = new BilletterieEnMemoire();

    @Override
    protected Billetterie billetterie() {
        return billetterie;
    }

    @Override
    protected SuiviDesBillets suivi() {
        return billetterie;
    }

    @Override
    protected IdentifiantEtablissement etablissement() {
        return IdentifiantEtablissement.capitaleNationale();
    }
}
