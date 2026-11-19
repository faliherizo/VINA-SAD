package ca.vinaitsolution.telesoin.application.consentement;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.consentement.ConsentementsParFinalite;
import ca.vinaitsolution.telesoin.domain.consentement.DepotDeclarationsDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.FinaliteDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.PolitiqueDesFinalites;
import ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.VerdictDeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;

/**
 * Adaptateur du port {@link ConsentementsParFinalite} (critère 16.18 du Devis, ADR-0028) : il lit les
 * finalités dans le référentiel de l'établissement et les déclarations de l'usager en base, à chaque
 * appel, puis laisse la {@link PolitiqueDesFinalites} décider.
 *
 * <p>Aucune mémoire entre deux appels : une révocation consignée produit son effet au traitement
 * suivant. Un traitement qu'aucune finalité active ne gouverne n'interroge pas la base des
 * déclarations — l'ordonnanceur des rappels en appelle des centaines à chaque passage.
 */
public class VerifierLesConsentementsParFinalite implements ConsentementsParFinalite {

    private final DepotDeclarationsDeConsentement depot;
    private final ConsulterLesReferentiels referentiels;

    public VerifierLesConsentementsParFinalite(DepotDeclarationsDeConsentement depot,
                                               ConsulterLesReferentiels referentiels) {
        this.depot = depot;
        this.referentiels = referentiels;
    }

    @Override
    public VerdictDeConsentement verifier(IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                                          TraitementSoumisAuConsentement traitement) {
        List<FinaliteDeConsentement> finalites = referentiels.referentiel(etablissement, FinaliteDeConsentement.REFERENTIEL)
                .valeurs().stream().map(FinaliteDeConsentement::depuis).toList();
        if (finalites.stream().noneMatch(finalite -> finalite.gouverne(traitement))) {
            return VerdictDeConsentement.admis();
        }
        return PolitiqueDesFinalites.verifier(traitement, finalites, depot.deLUsager(etablissement, usager));
    }
}
