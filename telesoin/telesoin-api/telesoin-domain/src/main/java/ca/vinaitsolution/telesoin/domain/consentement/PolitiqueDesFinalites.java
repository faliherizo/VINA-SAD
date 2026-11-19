package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Comparator;
import java.util.List;

/**
 * La décision d'un traitement au regard des consentements par finalité (critère 16.18 du Devis,
 * ADR-0028). Fonction pure : elle reçoit les finalités et les déclarations plutôt que d'aller les
 * chercher, et se teste sans base.
 *
 * <p>Un traitement que plusieurs finalités gouvernent doit les satisfaire toutes; le premier refus,
 * dans l'ordre du référentiel, donne le motif. Aucune finalité active ne le gouverne : il est admis —
 * l'établissement n'a soumis ce traitement à aucun consentement.
 */
public final class PolitiqueDesFinalites {

    private PolitiqueDesFinalites() {
    }

    public static VerdictDeConsentement verifier(TraitementSoumisAuConsentement traitement,
                                                 List<FinaliteDeConsentement> finalites,
                                                 List<DeclarationDeConsentement> declarations) {
        return finalites.stream()
                .filter(finalite -> finalite.gouverne(traitement))
                .map(finalite -> finalite.juger(etat(finalite.id(), declarations), traitement))
                .filter(verdict -> !verdict.estAdmis())
                .findFirst()
                .orElse(VerdictDeConsentement.admis());
    }

    /** L'état de l'usager sur cette finalité : celui de sa dernière déclaration. */
    public static EtatDuConsentement etat(IdentifiantValeur finalite, List<DeclarationDeConsentement> declarations) {
        return declarations.stream()
                .filter(declaration -> declaration.finalite().equals(finalite))
                .max(Comparator.comparingInt(DeclarationDeConsentement::rang))
                .map(DeclarationDeConsentement::etatApres)
                .orElse(EtatDuConsentement.NON_DECLARE);
    }
}
