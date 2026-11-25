package ca.vinaitsolution.telesoin.domain.billetterie;

import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/**
 * Port de lecture de la billetterie du soutien (ADR-0105) : les listes que lisent le demandeur, la file du soutien et
 * le rapport d'exploitation.
 *
 * <p>Contrat : chaque liste rend les demandes de la plus récente à la plus ancienne, avec leur historique complet;
 * {@link #de} ne rend que celles de l'établissement; {@link #ouvertesPendant} ne rend que celles ouvertes pendant la
 * période, bornes comprises, de tout établissement et de la supervision.
 */
public interface SuiviDesBillets {

    List<BilletDeSoutien> de(IdentifiantEtablissement etablissement);

    /** Les demandes que le soutien n'a pas encore fermées, de tout établissement et de la supervision. */
    List<BilletDeSoutien> nonFermees();

    List<BilletDeSoutien> ouvertesPendant(FenetreTemporelle periode);
}
