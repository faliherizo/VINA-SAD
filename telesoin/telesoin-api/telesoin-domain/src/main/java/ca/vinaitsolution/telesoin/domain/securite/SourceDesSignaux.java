package ca.vinaitsolution.telesoin.domain.securite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.List;

/**
 * Port de lecture des traces que la plateforme produit déjà : refus d'accès au journal, comptes
 * verrouillés, trames d'appareils inconnus. La détection n'écrit rien de plus; elle relit.
 */
public interface SourceDesSignaux {

    /** Occurrences de toutes les règles pour cet établissement, dans l'intervalle ]depuis, jusqua]. */
    List<Occurrence> occurrences(IdentifiantEtablissement etablissement, Instant depuis, Instant jusqua);
}
