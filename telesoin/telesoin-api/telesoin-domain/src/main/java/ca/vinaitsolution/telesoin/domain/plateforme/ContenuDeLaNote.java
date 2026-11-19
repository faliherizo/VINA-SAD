package ca.vinaitsolution.telesoin.domain.plateforme;

import java.time.LocalDate;
import java.util.List;

/**
 * Devis 15.3 (ADR-0038) — ce que dit une note de version : la version qu'elle annonce, son titre, le
 * jour où elle paraît dans l'écran « Nouveautés », le jour où la mise à jour prend effet en
 * production, et ses éléments.
 *
 * <p>La parution précède strictement la date d'effet : le critère exige une documentation fournie
 * <em>préalablement</em> au déploiement, et une note qui paraît le jour même n'a rien annoncé.
 *
 * @param publicationPrevueLe jour, au calendrier de la plateforme, où la note publiée devient lisible
 * @param dateDEffet          jour de la mise à jour en production
 */
public record ContenuDeLaNote(String numeroDeVersion, String titre, LocalDate publicationPrevueLe,
                              LocalDate dateDEffet, List<ElementDeNote> elements) {

    public static final int LONGUEUR_DU_NUMERO = 40;
    public static final int LONGUEUR_DU_TITRE = 200;
    public static final int ELEMENTS_AU_PLUS = 100;

    public ContenuDeLaNote {
        numeroDeVersion = exigerTexte(numeroDeVersion, LONGUEUR_DU_NUMERO, "Le numéro de version");
        titre = exigerTexte(titre, LONGUEUR_DU_TITRE, "Le titre de la note");
        if (publicationPrevueLe == null || dateDEffet == null) {
            throw new NoteDeVersionInvalide("Une note porte sa date de publication et sa date d'effet.");
        }
        if (!publicationPrevueLe.isBefore(dateDEffet)) {
            throw new NoteDeVersionInvalide("La note paraît avant la date d'effet de la mise à jour.");
        }
        if (elements == null || elements.size() > ELEMENTS_AU_PLUS) {
            throw new NoteDeVersionInvalide("Une note compte au plus %d éléments.".formatted(ELEMENTS_AU_PLUS));
        }
        elements = List.copyOf(elements);
    }

    /** Au moins une nouveauté ou une modification : la condition d'une publication. */
    public boolean annonceUnChangement() {
        return elements.stream().anyMatch(element -> element.rubrique().annonceUnChangement());
    }

    private static String exigerTexte(String valeur, int longueur, String quoi) {
        if (valeur == null || valeur.isBlank()) {
            throw new NoteDeVersionInvalide(quoi + " est obligatoire.");
        }
        String nettoyee = valeur.strip();
        if (nettoyee.length() > longueur) {
            throw new NoteDeVersionInvalide("%s tient en %d caractères.".formatted(quoi, longueur));
        }
        return nettoyee;
    }
}
