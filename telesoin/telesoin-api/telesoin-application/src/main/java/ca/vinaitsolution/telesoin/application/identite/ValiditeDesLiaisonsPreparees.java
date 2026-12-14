package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Duration;

/**
 * Combien de temps une liaison préparée attend la première connexion de la personne, dans un établissement (ADR-0261).
 * Paramètre daté du module « identite » ({@link PolitiquesParParametres#LIAISON_PREPAREE_JOURS}).
 */
@FunctionalInterface
public interface ValiditeDesLiaisonsPreparees {

    Duration validiteDesLiaisonsPreparees(IdentifiantEtablissement etablissement);
}
