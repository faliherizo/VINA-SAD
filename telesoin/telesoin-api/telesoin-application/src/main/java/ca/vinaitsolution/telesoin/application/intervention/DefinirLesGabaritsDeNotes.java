package ca.vinaitsolution.telesoin.application.intervention;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.questionnaire.CiblerUnFormulaire;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.intervention.DepotGabaritsDeNotes;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Administration des gabarits de notes (critère 4.9 du Devis, ADR-0057) : définir, cibler, retirer.
 *
 * <p>Un gabarit est un outil clinique au même titre qu'un formulaire : il se configure avec la même
 * permission ({@code questionnaires.questionnaires.configurer}), et sa règle d'applicabilité se vérifie
 * contre les mêmes dimensions de l'établissement ({@link CiblerUnFormulaire#exigerConnue}) — une faute de
 * frappe produirait sinon un gabarit que personne ne voit. Le type de note amorcé, s'il est nommé, doit être
 * une valeur active du référentiel des types d'intervention.
 */
public class DefinirLesGabaritsDeNotes {

    private static final String CONFIGURER = "questionnaires.questionnaires.configurer";

    private final DepotGabaritsDeNotes depot;
    private final CiblerUnFormulaire ciblage;
    private final ConsulterLesReferentiels referentiels;
    private final Supplier<UUID> identifiants;
    private final Clock horloge;

    public DefinirLesGabaritsDeNotes(DepotGabaritsDeNotes depot, CiblerUnFormulaire ciblage,
                                     ConsulterLesReferentiels referentiels, Supplier<UUID> identifiants, Clock horloge) {
        this.depot = depot;
        this.ciblage = ciblage;
        this.referentiels = referentiels;
        this.identifiants = identifiants;
        this.horloge = horloge;
    }

    /** La version en vigueur de chaque gabarit de l'établissement, retirés compris. */
    public List<GabaritDeNote> lister(ContexteAutorisation contexte) {
        contexte.exigerPermission(CONFIGURER, Role.ROLE_TS_PILOTAGE);
        return depot.enVigueur(contexte.etablissement());
    }

    /** Ajoute une version du gabarit — la première, ou la suivante; un retrait est une version inactive. */
    @Journalise(ActeJournalise.DEFINIR_UN_GABARIT_DE_NOTE)
    public GabaritDeNote definir(ContexteAutorisation contexte, String code, GabaritDeNote.Definition definition) {
        contexte.exigerPermission(CONFIGURER, Role.ROLE_TS_PILOTAGE);
        ciblage.exigerConnue(contexte, definition.applicabilite() == null ? Applicabilite.UNIVERSELLE
                : definition.applicabilite());
        if (definition.type() != null) {
            referentiels.exigerActive(contexte.etablissement(), NoteIntervention.REFERENTIEL_DU_TYPE,
                    definition.type().valeur());
        }
        GabaritDeNote gabarit = GabaritDeNote.definir(identifiants.get(), contexte.etablissement(), code, definition,
                depot.enVigueur(contexte.etablissement(), code), contexte.identifiantUtilisateur(), horloge.instant());
        depot.definir(gabarit);
        return gabarit;
    }
}
