package ca.vinaitsolution.telesoin.domain.identite;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * La vérification d'identité qui précède la réinitialisation du second facteur d'un titulaire (US-645, ADR-0244) : en
 * personne, la pièce examinée est attestée par qui fait le geste; par questions, toutes les réponses doivent concorder
 * avec celles que le titulaire a rédigées. Une case cochée ne suffit pas pour les questions : la plateforme compare
 * elle-même les réponses, et compte les essais faux ({@link QuestionsDeRecuperation#concordent}).
 *
 * @param pieceVerifiee l'attestation, en personne, de la pièce d'identité avec photo examinée
 * @param reponses      les réponses du titulaire, dans l'ordre des questions; vides en personne
 */
public record VerificationDIdentite(ModeDeVerificationDIdentite mode, boolean pieceVerifiee, List<String> reponses) {

    public VerificationDIdentite {
        if (mode == null) {
            throw new IdentiteNonVerifiee();
        }
        reponses = reponses == null ? List.of() : List.copyOf(reponses);
    }

    /** Masqué : les réponses ne vont ni au journal ni dans une trace d'exception. */
    @Override
    public String toString() {
        return "VerificationDIdentite[" + mode + ", réponses masquées]";
    }

    /**
     * Exige la vérification.
     *
     * @param questions les questions du titulaire, s'il en a rédigé; une vérification par questions les compare, ce
     *                  qui compte l'essai — à réenregistrer par l'appelant, juste ou faux
     * @throws IdentiteNonVerifiee              pièce non attestée, ou réponse fausse
     * @throws QuestionsDeRecuperationAbsentes  vérification par questions d'un compte qui n'en a aucune
     */
    public void exiger(Optional<QuestionsDeRecuperation> questions, EmpreinteMotDePasse empreintes, Instant maintenant) {
        if (mode == ModeDeVerificationDIdentite.EN_PERSONNE) {
            if (!pieceVerifiee) {
                throw new IdentiteNonVerifiee();
            }
            return;
        }
        QuestionsDeRecuperation redigees = questions.orElseThrow(QuestionsDeRecuperationAbsentes::new);
        if (!redigees.concordent(reponses, empreintes, maintenant)) {
            throw new IdentiteNonVerifiee();
        }
    }
}
