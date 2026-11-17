package ca.vinaitsolution.telesoin.domain.documentation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Une section du mode d'emploi, et ce qu'elle documente (FONC-S10).
 *
 * <p>Le rattachement reste à côté de la section plutôt qu'en elle : le guide qui répond aux
 * questions ne lit que le texte, et n'a pas à savoir d'où il vient pour le citer.
 */
public record ArticleDAide(RattachementDAide rattachement, SectionDAide section) {

    public ArticleDAide {
        if (rattachement == null || section == null) {
            throw new RegleMetierViolee("Un article d'aide porte une section et son rattachement.");
        }
    }
}
