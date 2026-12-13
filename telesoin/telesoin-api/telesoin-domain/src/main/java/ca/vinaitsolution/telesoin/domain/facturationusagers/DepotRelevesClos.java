package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;

/** Port des relevés clos : on les ajoute, on les lit, on ne les modifie jamais (US-630, ADR-0250). */
public interface DepotRelevesClos {

    Optional<ReleveClos> de(IdentifiantEtablissement etablissement, MoisDeFacturation mois);

    /** Les relevés clos de ces mois, bornes comprises, du plus ancien au plus récent. */
    List<ReleveClos> entre(IdentifiantEtablissement etablissement, MoisDeFacturation premier,
                           MoisDeFacturation dernier);

    /**
     * Ajoute un relevé clos.
     *
     * @throws MoisDejaClos si le mois l'est déjà : deux clôtures simultanées n'en gardent qu'une
     */
    void ajouter(ReleveClos releve);
}
