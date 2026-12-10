package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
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
 * <p>Une version anglaise est facultative (critère 1.2, ADR-0122) : rien n'en est déduit ni traduit
 * automatiquement. La note ne se lit en anglais que si son titre <em>et</em> chacun de ses éléments le sont;
 * sinon elle se lit entière en français.
 *
 * @param publicationPrevueLe jour, au calendrier de la plateforme, où la note publiée devient lisible
 * @param dateDEffet          jour de la mise à jour en production
 * @param titreAnglais        titre rédigé en anglais par l'exploitation; {@code null} s'il ne l'est pas
 */
public record ContenuDeLaNote(String numeroDeVersion, String titre, LocalDate publicationPrevueLe,
                              LocalDate dateDEffet, List<ElementDeNote> elements, String titreAnglais) {

    public static final int LONGUEUR_DU_NUMERO = 40;
    public static final int LONGUEUR_DU_TITRE = 200;
    public static final int ELEMENTS_AU_PLUS = 100;

    public ContenuDeLaNote {
        numeroDeVersion = exigerTexte(numeroDeVersion, LONGUEUR_DU_NUMERO, "Le numéro de version");
        titre = exigerTexte(titre, LONGUEUR_DU_TITRE, "Le titre de la note");
        titreAnglais = facultatif(titreAnglais, LONGUEUR_DU_TITRE, "Le titre anglais de la note");
        if (publicationPrevueLe == null || dateDEffet == null) {
            throw new NoteDeVersionInvalide("refus.domaine.plateforme.note-porte-date-publication-date-effet",
                    "Une note porte sa date de publication et sa date d'effet.");
        }
        if (!publicationPrevueLe.isBefore(dateDEffet)) {
            throw new NoteDeVersionInvalide("refus.domaine.plateforme.note-parait-avant-date-effet-mise-jour",
                    "La note paraît avant la date d'effet de la mise à jour.");
        }
        if (elements == null || elements.size() > ELEMENTS_AU_PLUS) {
            throw new NoteDeVersionInvalide("refus.domaine.plateforme.note-compte-elements",
                    "Une note compte au plus {{elementsAuPlus}} éléments.",
                    ParametreDeRefus.nombre("elementsAuPlus", ELEMENTS_AU_PLUS));
        }
        elements = List.copyOf(elements);
    }

    /** Une note sans version anglaise. */
    public ContenuDeLaNote(String numeroDeVersion, String titre, LocalDate publicationPrevueLe, LocalDate dateDEffet,
                           List<ElementDeNote> elements) {
        this(numeroDeVersion, titre, publicationPrevueLe, dateDEffet, elements, null);
    }

    /** Le titre et chaque élément ont leur version anglaise : la note peut se lire entière en anglais. */
    public boolean estRedigeeEnAnglais() {
        return titreAnglais != null && elements.stream().allMatch(element -> element.texteAnglais() != null);
    }

    /** Au moins une nouveauté ou une modification : la condition d'une publication. */
    public boolean annonceUnChangement() {
        return elements.stream().anyMatch(element -> element.rubrique().annonceUnChangement());
    }

    /** Un texte facultatif : vide vaut absent; présent, il tient dans sa longueur. */
    static String facultatif(String valeur, int longueur, String quoi) {
        return valeur == null || valeur.isBlank() ? null : exigerTexte(valeur, longueur, quoi);
    }

    private static String exigerTexte(String valeur, int longueur, String quoi) {
        if (valeur == null || valeur.isBlank()) {
            throw new NoteDeVersionInvalide("refus.domaine.plateforme.element-de-note-obligatoire",
                    "{{quoi}} est obligatoire.", ParametreDeRefus.texte("quoi", quoi));
        }
        String nettoyee = valeur.strip();
        if (nettoyee.length() > longueur) {
            throw new NoteDeVersionInvalide("refus.domaine.plateforme.tient-caracteres",
                    "{{quoi}} tient en {{longueur}} caractères.",
                    ParametreDeRefus.texte("quoi", String.valueOf(quoi)),
                    ParametreDeRefus.nombre("longueur", longueur));
        }
        return nettoyee;
    }
}
