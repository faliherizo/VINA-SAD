package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Un message échangé sur un mandat entre l'équipe qui le suit et le partenaire (critère 8.4, ADR-0047);
 * immuable, conservé en ajout seul, imputé à son auteur et à son côté.
 */
public record MessageDeMandat(UUID identifiant, UUID mandat, String auteur, CoteDeLEchange cote, Instant ecritLe,
                              String texte) {

    static final int TEXTE_MAXIMAL = 2000;

    public MessageDeMandat {
        Objects.requireNonNull(identifiant, "identifiant");
        Objects.requireNonNull(mandat, "mandat");
        texte = Coordonnees.nettoyer(texte, TEXTE_MAXIMAL, "Un message");
        if (auteur == null || auteur.isBlank() || cote == null || ecritLe == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.message-imputable-date-dit-quel-cote-vient",
                    "Un message est imputable, daté, et dit de quel côté il vient.");
        }
        if (texte == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.message-porte-texte", "Un message porte un texte.");
        }
    }
}
