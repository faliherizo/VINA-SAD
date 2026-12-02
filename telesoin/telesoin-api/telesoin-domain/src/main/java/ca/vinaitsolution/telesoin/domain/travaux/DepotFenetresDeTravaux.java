package ca.vinaitsolution.telesoin.domain.travaux;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port des fenêtres de travaux planifiés (ADR-0187). Communes à la plateforme : elles ne portent pas d'établissement,
 * seule leur portée en nomme. Une fenêtre ne se retire jamais; son annulation est sa dernière écriture.
 */
public interface DepotFenetresDeTravaux {

    /** Toutes les fenêtres, le début le plus tardif d'abord. */
    List<FenetreDeTravaux> toutes();

    Optional<FenetreDeTravaux> parIdentifiant(UUID identifiant);

    /** Inscrit une fenêtre nouvelle, ou son annulation. */
    void enregistrer(FenetreDeTravaux fenetre);
}
