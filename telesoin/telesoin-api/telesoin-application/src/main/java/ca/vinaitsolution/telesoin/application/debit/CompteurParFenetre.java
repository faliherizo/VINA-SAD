package ca.vinaitsolution.telesoin.application.debit;

import ca.vinaitsolution.telesoin.domain.debit.FenetreDeQuota;
import java.time.Instant;

/**
 * Compteur de requêtes par client et par fenêtre (Devis 19.2, 17.5; ADR-0049).
 *
 * <p>Contrat commun à toutes les implantations, vérifié par la même suite d'essais :
 * <ul>
 *   <li>{@link #incrementer} rend le nombre de requêtes de la fenêtre, celle-ci comprise : 1, puis 2…
 *       sans perte ni doublon sous des appels concurrents;</li>
 *   <li>deux clés, ou deux fenêtres, ne partagent jamais leur compte;</li>
 *   <li>{@link #oublierLesFenetresCloses} n'efface que les fenêtres finies avant l'instant donné.</li>
 * </ul>
 *
 * <p>La clé reçue est déjà une empreinte : aucun identifiant de compte ni adresse n'y figure en clair.
 */
public interface CompteurParFenetre {

    long incrementer(String cle, FenetreDeQuota fenetre);

    /** Oublie les fenêtres finies au plus tard à cet instant; rend le nombre de compteurs oubliés. */
    int oublierLesFenetresCloses(Instant avant);
}
