package ca.vinaitsolution.telesoin.domain.parc;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.util.List;
import java.util.Optional;

/** Port de persistance du parc d'appareils. */
public interface DepotParc {

    void enregistrer(Appareil appareil);

    Optional<Appareil> parNumeroDeSerie(ContexteAutorisation contexte, String numeroDeSerie);

    Page<Appareil> inventaire(ContexteAutorisation contexte, EtatAppareil etat,
                              FamilleAppareil famille, Pagination pagination);

    List<Appareil> chezLUsager(ContexteAutorisation contexte, IdentifiantUsager usager);

    /** Compteurs de parc exigés à la section 12 de l'avis, calculés en base. */
    CompteursParc compteurs(ContexteAutorisation contexte);

    record CompteursParc(long total, long actifs, long enReserve, long reattributions,
                         long enDefautOuPerdus) {
    }
}
