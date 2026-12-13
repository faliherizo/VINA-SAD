package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Un rôle qu'un groupe du fournisseur propose pour un compte, à sa première connexion institutionnelle, en attente de
 * la décision de l'administration de l'établissement (critère 18.8; ADR-0249).
 *
 * <p>Une proposition ne se décide qu'une fois, et ne s'efface pas : elle garde qui l'a confirmée ou refusée, et quand.
 *
 * @param groupe   le groupe qui a proposé le rôle
 * @param decision la décision, ou {@code null} tant qu'elle est en attente
 * @param decidee  qui a décidé, et quand; {@code null} tant qu'elle est en attente
 */
public record PropositionDeRole(UUID identifiant, IdentifiantEtablissement etablissement, String compte,
                                IdentifiantRole role, String groupe, Instant proposeeLe,
                                DecisionSurProposition decision, SignatureDeVersion decidee) {

    public PropositionDeRole {
        if (identifiant == null || etablissement == null || compte == null || compte.isBlank() || role == null
                || groupe == null || groupe.isBlank() || proposeeLe == null) {
            throw new RegleMetierViolee("refus.domaine.identite.proposition-role-complete",
                    "Une proposition de rôle nomme son établissement, le compte, le rôle, le groupe qui le propose et "
                    + "son instant.");
        }
        if ((decision == null) != (decidee == null)) {
            throw new RegleMetierViolee("refus.domaine.identite.decision-signee",
                    "Une décision sur une proposition de rôle est signée : par qui, et quand.");
        }
    }

    /** Une proposition nouvelle, en attente. */
    public static PropositionDeRole proposer(UUID identifiant, IdentifiantEtablissement etablissement, String compte,
                                             IdentifiantRole role, String groupe, Instant maintenant) {
        return new PropositionDeRole(identifiant, etablissement, compte, role, groupe, maintenant, null, null);
    }

    public boolean estEnAttente() {
        return decision == null;
    }

    public Optional<DecisionSurProposition> decisionPrise() {
        return Optional.ofNullable(decision);
    }

    /** La même proposition, décidée; une proposition déjà décidée ne se redécide pas. */
    public PropositionDeRole decider(DecisionSurProposition prise, SignatureDeVersion signature) {
        if (!estEnAttente()) {
            throw new RegleMetierViolee("refus.domaine.identite.proposition-deja-decidee",
                    "Cette proposition de rôle a déjà été décidée.");
        }
        return new PropositionDeRole(identifiant, etablissement, compte, role, groupe, proposeeLe, prise, signature);
    }
}
