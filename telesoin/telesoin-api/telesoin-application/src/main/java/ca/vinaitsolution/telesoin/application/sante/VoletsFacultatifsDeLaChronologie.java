package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;

/**
 * Les entrées qu'un module facultatif verse à la chronologie du dossier (ADR-0166) : mesures, alertes et synthèses de
 * la télésurveillance. Le dossier de santé n'en dépend pas : sans ce module, la chronologie n'a que ses propres volets.
 * Droits déjà vérifiés par l'appelant.
 */
public interface VoletsFacultatifsDeLaChronologie {

    /** Aucun module facultatif : la chronologie du soutien à domicile seule. */
    VoletsFacultatifsDeLaChronologie AUCUN = new VoletsFacultatifsDeLaChronologie() {
        @Override
        public List<ConsulterLaChronologie.Entree> recentes(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return List.of();
        }

        @Override
        public List<ConsulterLaChronologie.Entree> toutes(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return List.of();
        }
    };

    /** Les plus récentes, plafonnées pour l'écran. */
    List<ConsulterLaChronologie.Entree> recentes(ContexteAutorisation contexte, IdentifiantUsager usager);

    /** Toutes, page après page, pour l'export du dossier (ADR-0130). */
    List<ConsulterLaChronologie.Entree> toutes(ContexteAutorisation contexte, IdentifiantUsager usager);
}
