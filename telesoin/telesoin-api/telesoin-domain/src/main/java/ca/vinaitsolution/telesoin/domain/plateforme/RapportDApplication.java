package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.List;

/**
 * Ce qu'une application de modèle a fait, élément par élément (ADR-0009) : conservé, il répond à
 * « d'où vient cette valeur? » et prouve qu'une seconde application n'a rien changé.
 */
public record RapportDApplication(IdentifiantEtablissement etablissement, String modele, boolean aligner,
                                  String auteur, Instant appliqueA, List<Ligne> lignes) {

    public RapportDApplication {
        lignes = List.copyOf(lignes);
    }

    /** Ce qu'il est advenu d'un élément du modèle. */
    public enum Issue {
        AJOUTE,
        DEJA_PRESENT,
        ALIGNE,
        REFUSE
    }

    /**
     * @param element type et code, rôle ou paramètre visé, lisible tel quel
     * @param motif   raison d'un refus; vide sinon
     */
    public record Ligne(String categorie, String element, Issue issue, String motif) {
    }

    public long nombre(Issue issue) {
        return lignes.stream().filter(ligne -> ligne.issue() == issue).count();
    }
}
