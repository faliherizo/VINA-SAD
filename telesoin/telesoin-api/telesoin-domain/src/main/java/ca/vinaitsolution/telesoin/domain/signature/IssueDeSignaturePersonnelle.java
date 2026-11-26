package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Où en est une signature personnelle chez son fournisseur (ADR-0126). Signée, elle porte ce que le fournisseur
 * atteste : son identifiant du signataire, l'instant de la signature et le sceau horodaté de l'empreinte; dans tout
 * autre état, rien.
 */
public record IssueDeSignaturePersonnelle(Statut statut, Optional<SignatureRecueillie> signature) {

    /** Les états d'une enveloppe vus de Télésoin. */
    public enum Statut { EN_COURS, SIGNEE, REFUSEE, EXPIREE, ANNULEE }

    /**
     * @param signataire l'identifiant du signataire chez le fournisseur
     * @param sceau      le sceau CMS horodaté de l'empreinte, apposé à la signature
     */
    public record SignatureRecueillie(String signataire, Instant signeeLe, SceauElectronique sceau) {

        public SignatureRecueillie {
            if (signataire == null || signataire.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.signature.signataire-recueilli",
                    "Une signature recueillie nomme son signataire chez le fournisseur.");
            }
            Objects.requireNonNull(signeeLe, "signeeLe");
            Objects.requireNonNull(sceau, "sceau");
        }
    }

    public IssueDeSignaturePersonnelle {
        Objects.requireNonNull(statut, "statut");
        signature = Objects.requireNonNullElse(signature, Optional.<SignatureRecueillie>empty());
        if ((statut == Statut.SIGNEE) != signature.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.signature.issue-signee",
                    "Seule une signature personnelle signée porte la signature recueillie.");
        }
    }

    public static IssueDeSignaturePersonnelle signee(SignatureRecueillie signature) {
        return new IssueDeSignaturePersonnelle(Statut.SIGNEE, Optional.of(signature));
    }

    public static IssueDeSignaturePersonnelle sans(Statut statut) {
        return new IssueDeSignaturePersonnelle(statut, Optional.empty());
    }
}
