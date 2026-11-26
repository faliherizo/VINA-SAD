package ca.vinaitsolution.telesoin.domain.documentation;

import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Une section du mode d'emploi, et ce qu'elle documente (FONC-S10).
 *
 * <p>Le rattachement reste à côté de la section plutôt qu'en elle : le guide qui répond aux
 * questions ne lit que le texte, et n'a pas à savoir d'où il vient pour le citer.
 *
 * <p>La langue est celle du texte effectivement servi (critère 1.2, ADR-0122) : une page sans
 * traduction est servie en français, et l'écran doit pouvoir l'annoncer ainsi (WCAG 3.1.2).
 */
public record ArticleDAide(RattachementDAide rattachement, SectionDAide section, LangueDeLibelle langue) {

    public ArticleDAide {
        if (rattachement == null || section == null || langue == null) {
            throw new RegleMetierViolee("refus.domaine.documentation.article-aide-porte-section-rattachement-langue",
                    "Un article d'aide porte une section, son rattachement et sa langue.");
        }
    }

    /** Un article rédigé en français, langue de la plateforme. */
    public ArticleDAide(RattachementDAide rattachement, SectionDAide section) {
        this(rattachement, section, LangueDeLibelle.FRANCAIS);
    }
}
