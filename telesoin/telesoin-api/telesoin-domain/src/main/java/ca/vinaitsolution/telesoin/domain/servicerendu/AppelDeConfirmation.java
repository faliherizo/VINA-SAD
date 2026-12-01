package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * La preuve d'une confirmation par appel téléphonique (critère 7.6, ADR-0103) : l'appel tel que la personne de
 * l'équipe le consigne — quand elle a appelé, si elle a joint quelqu'un, qui, et ce qu'il en ressort. Qui a appelé est
 * l'auteur de la version. Aucune téléphonie n'est intégrée : un adaptateur de téléphonie, derrière le même mécanisme,
 * pourrait un jour remplir ces champs depuis le journal d'appels.
 *
 * @param interlocuteur qui a répondu, si l'appel a joint quelqu'un : l'usager, sa fille…
 * @param issue         ce qu'il ressort de l'appel, ou ce qui s'est passé faute de joindre (boîte vocale…)
 */
public record AppelDeConfirmation(Instant appeleLe, boolean joint, Optional<String> interlocuteur, String issue)
        implements PreuveDeConfirmation {

    static final int INTERLOCUTEUR_MAXIMAL = 100;
    static final int ISSUE_MAXIMALE = 500;

    public AppelDeConfirmation {
        if (appeleLe == null) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.dites-quand-appel-eu-lieu",
                    "Dites quand l'appel a eu lieu.");
        }
        interlocuteur = Objects.requireNonNullElse(interlocuteur, Optional.<String>empty()).map(String::strip)
                .filter(texte -> !texte.isEmpty());
        if (joint && interlocuteur.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.appel-joint-quelqu-dit-repondu",
                    "Un appel qui a joint quelqu'un dit qui a répondu.");
        }
        if (!joint && interlocuteur.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.appel-joint-personne-interlocuteur",
                    "Un appel qui n'a joint personne n'a pas d'interlocuteur.");
        }
        if (interlocuteur.map(String::length).orElse(0) > INTERLOCUTEUR_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.interlocuteur-tient-caracteres",
                    "L'interlocuteur tient en {{interlocuteurMaximal}} caractères.",
                    ParametreDeRefus.texte("interlocuteurMaximal", String.valueOf(INTERLOCUTEUR_MAXIMAL)));
        }
        issue = issue == null ? "" : issue.strip();
        if (issue.isEmpty() || issue.length() > ISSUE_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.dites-ressort-appel-caracteres-plus",
                    "Dites ce qu'il ressort de l'appel, en {{issueMaximale}} caractères au plus.",
                    ParametreDeRefus.texte("issueMaximale", String.valueOf(ISSUE_MAXIMALE)));
        }
    }

    @Override
    public ModeDeConfirmation mode() {
        return ModeDeConfirmation.APPEL_DE_CONFIRMATION;
    }
}
