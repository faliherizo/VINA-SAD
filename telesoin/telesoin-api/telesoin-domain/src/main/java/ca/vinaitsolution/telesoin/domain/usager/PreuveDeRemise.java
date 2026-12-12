package ca.vinaitsolution.telesoin.domain.usager;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Ce que l'usager saisit pour activer son invitation (US-643, ADR-0244) : le code de remise reçu par un autre canal
 * que le lien, et sa date de naissance, comparée à celle de la fiche. Le NAM n'est jamais demandé : c'est un
 * identifiant, non un secret.
 */
public record PreuveDeRemise(CodeDeRemise code, LocalDate dateDeNaissance) {

    public PreuveDeRemise {
        Objects.requireNonNull(code);
        Objects.requireNonNull(dateDeNaissance);
    }
}
