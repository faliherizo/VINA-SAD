package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.consentement.ConsentementsParFinalite;
import ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.VerdictDeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.MotifDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.util.Set;

/**
 * Doublures du port des consentements par finalité (critère 16.18), pour les cas d'utilisation qui le
 * consultent sans en éprouver la règle : celle-ci l'est dans le domaine et par
 * {@code VerifierLesConsentementsParFinaliteTest}.
 */
public final class ConsentementsParFinaliteDEssai {

    private ConsentementsParFinaliteDEssai() {
    }

    /** Aucune finalité ne gouverne rien : tout traitement est admis, comme avant le lot 10. */
    public static ConsentementsParFinalite toutAdmis() {
        return (etablissement, usager, traitement) -> VerdictDeConsentement.admis();
    }

    /** Ces usagers ont refusé ce traitement; les autres, et les autres traitements, sont admis. */
    public static ConsentementsParFinalite refuse(TraitementSoumisAuConsentement refuse, IdentifiantUsager... usagers) {
        Set<IdentifiantUsager> vises = Set.of(usagers);
        return (etablissement, usager, traitement) -> traitement == refuse && vises.contains(usager)
                ? VerdictDeConsentement.refuse(MotifDeRefus.de("refus.domaine.consentement.finalite-refusee",
                        "L'usager a refusé de consentir à la finalité « {{finalite}} », qui encadre {{traitement}} : le "
                                + "traitement est refusé.", ParametreDeRefus.texte("finalite", "Essai"),
                        ParametreDeRefus.texte("traitement", traitement.enClair())))
                : VerdictDeConsentement.admis();
    }
}
