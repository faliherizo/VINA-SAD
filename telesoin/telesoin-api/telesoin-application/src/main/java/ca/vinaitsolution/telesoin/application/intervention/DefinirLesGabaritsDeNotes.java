package ca.vinaitsolution.telesoin.application.intervention;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.questionnaire.CiblerUnFormulaire;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.intervention.BrouillonDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.DepotGabaritsDeNotes;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.SituationDeSaisie;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Administration des gabarits de notes (critères 4.9 et 4.10 du Devis, ADR-0057, ADR-0219) : essayer, puis
 * publier une version — la première, ou la suivante. La liste et le retrait daté vivent dans
 * {@link VersionsDesGabaritsDeNotes}.
 *
 * <p>Un gabarit est un outil clinique au même titre qu'un formulaire : il se configure avec la même
 * permission ({@code questionnaires.questionnaires.configurer}), et sa règle d'applicabilité se vérifie
 * contre les mêmes dimensions de l'établissement ({@link CiblerUnFormulaire#exigerConnue}) — une faute de
 * frappe produirait sinon un gabarit que personne ne voit. Le type de note amorcé, s'il est nommé, doit être
 * une valeur active du référentiel des types d'intervention.
 *
 * <p>L'essai (US-615) passe par les mêmes vérifications que la publication et construit la version qu'elle
 * produirait, évaluée sur une situation d'exemple : rien n'est écrit, aucune intervenante ne la voit.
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

    /**
     * Ce que l'essai rend : la version que la publication produirait, et pourquoi elle ne serait pas proposée
     * dans la situation d'exemple — vide si elle le serait.
     */
    public record Essai(GabaritDeNote version, List<String> motifs) {

        public Essai {
            motifs = List.copyOf(motifs);
        }

        public boolean estPropose() {
            return motifs.isEmpty();
        }

        /** Ce dont un brouillon ouvert depuis cette version partirait. */
        public BrouillonDeNote.Contenu amorce() {
            return version.amorce();
        }
    }

    /** Publie une version du gabarit — la première, ou la suivante. */
    @Journalise(ActeJournalise.DEFINIR_UN_GABARIT_DE_NOTE)
    public GabaritDeNote definir(ContexteAutorisation contexte, String code, GabaritDeNote.Definition definition) {
        GabaritDeNote gabarit = preparer(contexte, code, definition);
        depot.definir(gabarit);
        return gabarit;
    }

    /** Essaie la version que la publication produirait, sur une situation d'exemple; rien n'est écrit. */
    @Journalise(ActeJournalise.ESSAYER_UN_GABARIT_DE_NOTE)
    public Essai essayer(ContexteAutorisation contexte, String code, GabaritDeNote.Definition definition,
                         SituationDeSaisie situation) {
        GabaritDeNote version = preparer(contexte, code, definition);
        return new Essai(version, version.motifsDeNonProposition(
                situation == null ? SituationDeSaisie.inconnue() : situation));
    }

    private GabaritDeNote preparer(ContexteAutorisation contexte, String code, GabaritDeNote.Definition definition) {
        contexte.exigerPermission(CONFIGURER, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
        ciblage.exigerConnue(contexte, definition.applicabilite() == null ? Applicabilite.UNIVERSELLE
                : definition.applicabilite());
        if (definition.type() != null) {
            referentiels.exigerActive(contexte.etablissement(), NoteIntervention.REFERENTIEL_DU_TYPE,
                    definition.type().valeur());
        }
        return GabaritDeNote.definir(identifiants.get(), contexte.etablissement(), code, definition,
                depot.enVigueur(contexte.etablissement(), code), contexte.identifiantUtilisateur(), horloge.instant());
    }
}
