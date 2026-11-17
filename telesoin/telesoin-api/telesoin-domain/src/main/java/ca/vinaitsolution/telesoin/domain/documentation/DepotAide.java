package ca.vinaitsolution.telesoin.domain.documentation;

import java.util.List;

/**
 * Le mode d'emploi, tel que la plateforme le publie, découpé par module (FONC-S10). Source unique,
 * lue par l'écran d'aide, par l'aide de l'application mobile et par le guide qui répond.
 */
public interface DepotAide {

    /** Tous les articles de la version déployée, module par module, dans l'ordre de rédaction. */
    List<ArticleDAide> articles();
}
