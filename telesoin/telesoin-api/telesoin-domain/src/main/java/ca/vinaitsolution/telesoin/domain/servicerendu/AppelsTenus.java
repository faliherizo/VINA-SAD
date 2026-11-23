package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;

/** Port de lecture des appels tenus avec un usager (critère 5.8, ADR-0074), offert par les communications. */
public interface AppelsTenus {

    /** Les appels de l'usager ouverts sur la période, du plus ancien au plus récent. */
    List<AppelTenu> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager, Intervalle periode);
}
