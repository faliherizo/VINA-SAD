package ca.vinaitsolution.telesoin.domain.charge;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import java.util.List;
import java.util.Set;

/**
 * Port de lecture de la planification (ADR-0040) et des services rendus (ADR-0043) pour la charge de travail
 * (ADR-0045) : les occurrences de l'équipe et celles où l'un de ses membres est assigné, qui touchent la
 * période, annulées comprises, chacune avec la durée rendue si son service a été confirmé.
 */
public interface ActivitesDeTravail {

    List<ActiviteDeTravail> deLEquipe(ContexteAutorisation contexte, IdentifiantEquipe equipe, Set<String> membres,
                                      Intervalle periode);
}
