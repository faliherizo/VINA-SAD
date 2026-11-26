package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;

/**
 * Port de lecture du registre d'exploitation des tentatives sur compte inconnu (Devis 18.13, US-474, ADR-0130).
 *
 * <p>Registre de la <strong>plateforme</strong>, sans établissement : un identifiant qu'aucun compte ne porte
 * n'appartient à personne. Sa lecture ne prend donc pas de contexte d'établissement; c'est le cas d'utilisation qui la
 * réserve à l'exploitation. La période et la page sont appliquées en base.
 */
public interface RegistreDesTentativesSurCompteInconnu {

    /** Les tentatives survenues pendant la période, les plus récentes d'abord, page par page. */
    Page<TentativeSurCompteInconnu> pendant(FenetreTemporelle periode, Pagination pagination);
}
