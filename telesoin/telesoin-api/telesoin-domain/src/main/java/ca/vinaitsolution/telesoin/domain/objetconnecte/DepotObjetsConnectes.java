package ca.vinaitsolution.telesoin.domain.objetconnecte;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.util.List;
import java.util.Optional;

/** Port des appairages et des trames reçues. */
public interface DepotObjetsConnectes {

    void enregistrerAppairage(AppairageAppareil appairage);

    /**
     * Appairage actif d'un appareil, sans contexte d'autorisation.
     *
     * <p>L'ingestion ne dispose d'aucune identité d'utilisateur : c'est un appareil qui parle. La
     * recherche se fait donc sur le seul numéro de série, et l'établissement est <em>déduit</em> de
     * l'appairage trouvé — jamais fourni par l'appelant, qui pourrait le choisir.
     */
    Optional<AppairageAppareil> appairageActif(String numeroDeSerie);

    /**
     * Vrai si l'appareil est apparié en ce moment, <strong>dans n'importe quel établissement</strong> : un appareil
     * n'émet que pour un seul usager. Ne rend qu'un booléen, sans rien de l'appairage trouvé ailleurs (ADR-0090).
     */
    default boolean appareilApparie(String numeroDeSerie) {
        return appairageActif(numeroDeSerie).isPresent();
    }

    Optional<AppairageAppareil> appairageActif(ContexteAutorisation contexte, String numeroDeSerie);

    List<AppairageAppareil> appairagesDe(ContexteAutorisation contexte, IdentifiantUsager usager);

    Page<AppairageAppareil> appairages(ContexteAutorisation contexte, Pagination pagination);

    /** Conserve la trame brute, décodée ou non — c'est ce qui rend un rejeu possible. */
    void archiverLaTrame(TrameRecue trame, String etablissement, String resultat);

    Page<TrameArchivee> trames(ContexteAutorisation contexte, String numeroDeSerie,
                               Pagination pagination);

    record TrameArchivee(String numeroDeSerie, String codeModele, String charge,
                         java.time.Instant recueA, String resultat) {
    }
}
