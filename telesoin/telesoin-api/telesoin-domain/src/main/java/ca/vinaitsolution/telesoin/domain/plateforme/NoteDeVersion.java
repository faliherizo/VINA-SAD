package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Devis 15.3 (ADR-0038) — la documentation d'une mise à jour, remise avant son déploiement en
 * production : nouveautés, modifications, impacts connus et actions attendues, par public.
 *
 * <p>Rédigée en brouillon par l'exploitation, elle se modifie tant qu'elle n'est pas publiée. La
 * publication la fige — ce qui a été annoncé ne se réécrit pas après coup — et n'est admise
 * qu'avant la date d'effet : publiée le jour même ou après, elle ne serait plus préalable.
 *
 * <p>Elle complète les notes de livraison ({@link NoteDeLivraison}), tirées de l'historique git une
 * fois le changement livré : celles-ci disent ce qui a été fait, la note de version dit aux
 * personnes ce qui va changer pour elles.
 */
public final class NoteDeVersion {

    private final UUID identifiant;
    private final ContenuDeLaNote contenu;
    private final Signature redaction;
    private final Signature publication;

    /** Qui a fait le geste, et quand. */
    public record Signature(String par, Instant a) {

        public Signature {
            if (par == null || par.isBlank() || a == null) {
                throw new NoteDeVersionInvalide("refus.domaine.plateforme.geste-note-nomme-auteur-instant",
                        "Un geste sur une note nomme son auteur et son instant.");
            }
        }
    }

    /** @param publication {@code null} tant que la note est un brouillon */
    public NoteDeVersion(UUID identifiant, ContenuDeLaNote contenu, Signature redaction, Signature publication) {
        if (identifiant == null || contenu == null || redaction == null) {
            throw new NoteDeVersionInvalide("refus.domaine.plateforme.note-porte-identifiant-contenu-redaction",
                    "Une note porte un identifiant, un contenu et sa rédaction.");
        }
        this.identifiant = identifiant;
        this.contenu = contenu;
        this.redaction = redaction;
        this.publication = publication;
    }

    public static NoteDeVersion rediger(UUID identifiant, ContenuDeLaNote contenu, Signature redaction) {
        return new NoteDeVersion(identifiant, contenu, redaction, null);
    }

    /** Remplace le contenu d'un brouillon; la rédaction reste celle d'origine. */
    public NoteDeVersion modifier(ContenuDeLaNote nouveau) {
        exigerBrouillon("se modifier");
        return new NoteDeVersion(identifiant, nouveau, redaction, null);
    }

    /**
     * @param aujourdHui jour de la publication, au calendrier de la plateforme
     * @throws NoteDeVersionInvalide note déjà publiée, publiée trop tard, ou qui n'annonce rien
     */
    public NoteDeVersion publier(Signature geste, LocalDate aujourdHui) {
        exigerBrouillon("se publier de nouveau");
        if (!aujourdHui.isBefore(contenu.dateDEffet())) {
            throw new NoteDeVersionInvalide("refus.domaine.plateforme.note-publie-avant-date-effet-publiee-jour",
                    "La note se publie avant la date d'effet du {{dateDEffet}} : publiée ce jour ou après, "
                    + "elle n'annoncerait plus rien.",
                    ParametreDeRefus.texte("dateDEffet", String.valueOf(contenu.dateDEffet())));
        }
        if (!contenu.annonceUnChangement()) {
            throw new NoteDeVersionInvalide("refus.domaine.plateforme.note-publiee-annonce-moins-nouveaute-modification",
                    "Une note publiée annonce au moins une nouveauté ou une modification.");
        }
        return new NoteDeVersion(identifiant, contenu, redaction, geste);
    }

    public EtatDeLaNote etat() {
        return publication == null ? EtatDeLaNote.BROUILLON : EtatDeLaNote.PUBLIEE;
    }

    /** Publiée, et parue ce jour-là : l'écran « Nouveautés » la montre. */
    public boolean estParueLe(LocalDate jour) {
        return publication != null && !jour.isBefore(contenu.publicationPrevueLe());
    }

    /** La mise à jour annoncée a pris effet ce jour-là. */
    public boolean estEnVigueurLe(LocalDate jour) {
        return !jour.isBefore(contenu.dateDEffet());
    }

    public UUID identifiant() {
        return identifiant;
    }

    public ContenuDeLaNote contenu() {
        return contenu;
    }

    public Signature redaction() {
        return redaction;
    }

    public Optional<Signature> publication() {
        return Optional.ofNullable(publication);
    }

    private void exigerBrouillon(String geste) {
        if (publication != null) {
            throw new NoteDeVersionInvalide("refus.domaine.plateforme.note-version-publiee",
                    "La note de la version {{numeroDeVersion}} est publiée : elle ne peut plus {{geste}}.",
                    ParametreDeRefus.texte("numeroDeVersion", String.valueOf(contenu.numeroDeVersion())),
                    ParametreDeRefus.texte("geste", String.valueOf(geste)));
        }
    }
}
