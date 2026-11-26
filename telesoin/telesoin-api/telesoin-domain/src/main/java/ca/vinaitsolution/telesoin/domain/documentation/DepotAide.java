package ca.vinaitsolution.telesoin.domain.documentation;

import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import java.util.List;

/**
 * Le mode d'emploi, tel que la plateforme le publie, découpé par module (FONC-S10). Source unique,
 * lue par l'écran d'aide, par l'aide de l'application mobile et par le guide qui répond.
 */
@FunctionalInterface
public interface DepotAide {

    /**
     * Les articles de la version déployée dans la langue demandée (critère 1.2, ADR-0122), module par module,
     * dans l'ordre de rédaction : même structure et mêmes écrans dans chaque langue; une page (un module) sans
     * traduction reste en français, et chaque article le dit par sa langue.
     */
    List<ArticleDAide> articles(LangueDeLibelle langue);

    /** Les articles en français, langue de la plateforme. */
    default List<ArticleDAide> articles() {
        return articles(LangueDeLibelle.FRANCAIS);
    }
}
