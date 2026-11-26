package ca.vinaitsolution.telesoin.domain.mesure;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.time.Instant;
import java.util.List;

/**
 * Port de persistance des mesures. Défini par le domaine, implémenté en infrastructure.
 *
 * <p>Toute lecture exige un {@link ContexteAutorisation} : aucune signature de ce port ne permet de
 * lire des mesures sans contexte d'établissement (décision d'architecture AD-05). Les tests
 * d'architecture vérifient automatiquement cette propriété sur l'ensemble des dépôts.
 */
public interface DepotMesures {

    /** Enregistre une mesure. Écriture seule : jamais de mise à jour en place. */
    void enregistrer(Mesure mesure);

    List<Mesure> historique(ContexteAutorisation contexte, IdentifiantUsager usager,
                            Parametre parametre, Instant depuis, Instant jusqua);

    List<Mesure> dernieresMesures(ContexteAutorisation contexte, IdentifiantUsager usager, int limite);

    /**
     * Les mesures de l'usager, page par page, de la plus anciennement prise à la plus récente — identifiant en second critère, pour un ordre total :
     * l'export du dossier les lit toutes, sans plafond et sans les tenir toutes dans une seule requête (ADR-0130).
     */
    List<Mesure> duDossierParPage(ContexteAutorisation contexte, IdentifiantUsager usager, Pagination pagination);

}
