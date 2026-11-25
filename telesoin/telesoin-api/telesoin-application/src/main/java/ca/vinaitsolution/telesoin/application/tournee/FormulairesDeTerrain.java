package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee;
import java.time.Instant;
import java.util.List;

/**
 * Port vers les formulaires de l'intervenant (critères 4.9 et 6.8, ADR-0118) : lire ceux qui s'appliquent à un usager
 * visité, et y verser une fiche remplie hors ligne — avec les droits, les règles et le moteur de ce module.
 */
public interface FormulairesDeTerrain {

    /** Aucun formulaire : une composition sans ce module n'emporte ni ne reçoit de formulaire. */
    FormulairesDeTerrain AUCUN = new FormulairesDeTerrain() {
        @Override
        public List<FormulaireDeTournee> applicables(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return List.of();
        }

        @Override
        public void remplir(ContexteAutorisation contexte, IdentifiantUsager usager, SaisieDeFormulaire saisie,
                            Instant rempliA) {
            throw new RegleMetierViolee("Les formulaires ne sont pas offerts dans votre établissement.");
        }
    };

    /** Vide si la personne ne remplit pas de formulaire, ou si le module est éteint. */
    List<FormulaireDeTournee> applicables(ContexteAutorisation contexte, IdentifiantUsager usager);

    /**
     * @param rempliA instant de la saisie sur l'appareil : la version en vigueur alors fait foi
     * @throws RegleMetierViolee si la version emportée n'est pas celle-là, ou si une réponse n'est pas recevable
     */
    void remplir(ContexteAutorisation contexte, IdentifiantUsager usager, SaisieDeFormulaire saisie, Instant rempliA);
}
