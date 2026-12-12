package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotDeclarationsDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.EtatDuConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.FinaliteDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.PolitiqueDesFinalites;
import ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.FinalitePortailAbsente;
import ca.vinaitsolution.telesoin.domain.usager.PortailNonConsenti;
import java.util.List;

/**
 * Le consentement « portail » lu dans les finalités de l'établissement et les déclarations de l'usager (US-642, critère
 * 16.18, ADR-0028).
 *
 * <p>Plus strict que la règle commune des finalités, qui admet un traitement qu'aucune finalité ne gouverne, ou qu'une
 * finalité « par opposition » laisse faire tant que l'usager ne refuse pas : ouvrir un compte exige un accord consigné
 * à chaque finalité active qui gouverne le portail. Sans finalité, l'établissement la définit d'abord.
 */
public final class ConsentementAuPortailParFinalite implements ConsentementAuPortail {

    private final ConsulterLesReferentiels referentiels;
    private final DepotDeclarationsDeConsentement declarations;

    public ConsentementAuPortailParFinalite(ConsulterLesReferentiels referentiels,
                                            DepotDeclarationsDeConsentement declarations) {
        this.referentiels = referentiels;
        this.declarations = declarations;
    }

    @Override
    public void exigerAccorde(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
        List<FinaliteDeConsentement> duPortail = referentiels.referentiel(etablissement,
                        FinaliteDeConsentement.REFERENTIEL).valeurs().stream().map(FinaliteDeConsentement::depuis)
                .filter(finalite -> finalite.gouverne(TraitementSoumisAuConsentement.PORTAIL)).toList();
        if (duPortail.isEmpty()) {
            throw new FinalitePortailAbsente();
        }
        List<DeclarationDeConsentement> deLUsager = declarations.deLUsager(etablissement, usager);
        duPortail.stream()
                .filter(finalite -> PolitiqueDesFinalites.etat(finalite.id(), deLUsager) != EtatDuConsentement.ACCORDE)
                .findFirst().ifPresent(finalite -> {
                    throw new PortailNonConsenti(finalite.libelle());
                });
    }
}
