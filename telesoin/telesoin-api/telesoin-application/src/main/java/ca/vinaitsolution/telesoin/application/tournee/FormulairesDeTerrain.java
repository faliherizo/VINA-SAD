package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.PreremplissageDeTournee;
import java.time.Instant;
import java.util.List;

/**
 * Port vers les formulaires de l'intervenant (critères 4.9 et 6.8, ADR-0118) : lire ceux qui s'appliquent à un usager
 * visité, lire les valeurs du dossier qui préremplissent ceux qui sont emportés (ADR-0143), et y verser une fiche remplie
 * hors ligne — avec les droits, les règles et le moteur de ce module.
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
            throw new RegleMetierViolee("refus.application.tournee.formulaires-offerts-votre-etablissement",
                    "Les formulaires ne sont pas offerts dans votre établissement.");
        }
    };

    /** Vide si la personne ne remplit pas de formulaire, ou si le module est éteint. */
    List<FormulaireDeTournee> applicables(ContexteAutorisation contexte, IdentifiantUsager usager);

    /**
     * Les valeurs du dossier qui préremplissent les questions des formulaires emportés pour cet usager, lues maintenant
     * sous les droits de la personne (critère 6.8, ADR-0143) : celles que les questions déclarent, et rien d'autre. Une
     * source sans donnée au dossier n'emporte rien; la question part vide. Aucune par défaut : un branchement qui ne lit
     * pas le dossier n'en emporte rien (refus par défaut).
     *
     * @param emportes les formulaires que l'appareil remplira hors ligne pour cet usager
     * @param lueA     instant de la lecture, cité par l'écran et comparé au rejeu
     */
    default List<PreremplissageDeTournee> preremplissages(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                          List<FormulaireDeTournee> emportes, Instant lueA) {
        return List.of();
    }

    /**
     * @param rempliA instant de la saisie sur l'appareil : la version en vigueur alors fait foi
     * @throws RegleMetierViolee si la version emportée n'est pas celle-là, ou si une réponse n'est pas recevable
     */
    void remplir(ContexteAutorisation contexte, IdentifiantUsager usager, SaisieDeFormulaire saisie, Instant rempliA);
}
