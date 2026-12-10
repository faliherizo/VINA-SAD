package ca.vinaitsolution.telesoin.application.analytique;

import java.time.Instant;
import java.util.List;

/**
 * Les échecs d'authentification récents au flux analytique, par compte (critère 11.3, Devis 17.5; ADR-0098, ADR-0210).
 *
 * <p>Contrat commun à toutes les implantations, vérifié par la même suite d'essais :
 * <ul>
 *   <li>{@link #depuis} rend les échecs d'une clé survenus <em>après</em> la limite, du plus ancien au plus récent;</li>
 *   <li>{@link #noter} oublie, toutes clés confondues, les échecs survenus au plus tard à la limite : la mémoire
 *       des échecs ne dépasse jamais la fenêtre du frein;</li>
 *   <li>{@link #effacer} n'efface que la clé donnée;</li>
 *   <li>deux clés ne partagent jamais leurs échecs.</li>
 * </ul>
 *
 * <p>La clé reçue est déjà une empreinte : aucun nom de compte n'y figure en clair.
 */
public interface EchecsDuFlux {

    void noter(String cle, Instant moment, Instant limite);

    List<Instant> depuis(String cle, Instant limite);

    void effacer(String cle);
}
