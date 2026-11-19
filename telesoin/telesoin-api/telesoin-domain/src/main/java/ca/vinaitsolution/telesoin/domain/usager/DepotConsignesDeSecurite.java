package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port des consignes de sécurité (critère 3.5 du Devis), toujours lues dans l'établissement du contexte. */
public interface DepotConsignesDeSecurite {

    void ajouter(ConsigneDeSecurite consigne);

    /**
     * Inscrit le retrait d'une consigne.
     *
     * @throws ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee si elle a été retirée entre-temps
     */
    void retirer(ConsigneDeSecurite retiree);

    Optional<ConsigneDeSecurite> parIdentifiant(ContexteAutorisation contexte, IdentifiantUsager usager, UUID consigne);

    /** Toutes les consignes de l'usager, retirées et échues comprises, les plus récentes d'abord. */
    List<ConsigneDeSecurite> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager);

    /**
     * Les consignes en vigueur ce jour-là pour ces usagers, en une interrogation.
     *
     * <p>C'est la lecture que les autres modules consommeront : l'agenda d'une journée, une route, la
     * liste de visites de l'application mobile portent des dizaines d'usagers à la fois.
     */
    List<ConsigneDeSecurite> enVigueurPour(ContexteAutorisation contexte, Collection<IdentifiantUsager> usagers,
                                           LocalDate jour);
}
