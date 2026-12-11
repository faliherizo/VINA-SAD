package ca.vinaitsolution.telesoin.application.intervention;

import ca.vinaitsolution.telesoin.application.questionnaire.SourcesDuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.intervention.DepotInterventions;
import ca.vinaitsolution.telesoin.domain.intervention.DerniereNote;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * Sources tirées de la dernière note d'intervention de l'usager (critère 4.4, US-614, ADR-0217) : son résumé et le
 * jour de l'intervention qu'elle documente ({@link DerniereNote}).
 *
 * <p>La note se lit par le port du module des interventions, et seulement par qui peut consulter le dossier clinique :
 * sans la permission {@value #CONSULTER}, ou hors de sa portée d'équipe, la source reste muette (refus par défaut). Les
 * notes se lisent de la plus récente à la plus ancienne; la première page suffit à trouver la dernière, une
 * rectification reprenant l'instant de la note qu'elle corrige. La date de la donnée est l'instant de l'intervention.
 */
public class SourcesDeLaDerniereNote implements SourcesDuDossier {

    public static final String DERNIERE_NOTE = "NOTE.DERNIERE";
    public static final String JOUR_DE_LA_DERNIERE_NOTE = "NOTE.JOUR_DE_LA_DERNIERE";
    static final String CONSULTER = "dossier-sante.dossier.consulter";

    /** Assez de notes récentes pour qu'une note et ses rectifications se lisent ensemble. */
    private static final Pagination NOTES_LUES = new Pagination(0, 20);

    private static final Map<String, BiFunction<NoteIntervention, ZoneId, String>> LECTURES = Map.of(
            DERNIERE_NOTE, (note, fuseau) -> note.resume(),
            JOUR_DE_LA_DERNIERE_NOTE, (note, fuseau) -> note.realiseeA().atZone(fuseau).toLocalDate().toString());

    private final DepotInterventions notes;
    private final PorteeDAccesAuDossier portee;
    private final CalendrierDesEtablissements calendrier;

    public SourcesDeLaDerniereNote(DepotInterventions notes, PorteeDAccesAuDossier portee,
                                   CalendrierDesEtablissements calendrier) {
        this.notes = notes;
        this.portee = portee;
        this.calendrier = calendrier;
    }

    @Override
    public List<SourceDeclaree> declarees() {
        return List.of(
                new SourceDeclaree(DERNIERE_NOTE, "Dernière note d'intervention (résumé)", TypeQuestion.TEXTE),
                new SourceDeclaree(JOUR_DE_LA_DERNIERE_NOTE, "Jour de la dernière intervention documentée",
                        TypeQuestion.DATE));
    }

    @Override
    public Map<String, OrigineDuPreremplissage> lire(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                     Set<String> codes, Instant maintenant) {
        Map<String, OrigineDuPreremplissage> lues = new LinkedHashMap<>();
        if (codes.stream().noneMatch(LECTURES::containsKey) || !lisible(contexte, usager)) {
            return lues;
        }
        Optional<NoteIntervention> derniere = DerniereNote.parmi(notes.notesDe(contexte, usager, NOTES_LUES)
                .elements());
        ZoneId fuseau = calendrier.horlogeDe(contexte.etablissement()).getZone();
        derniere.ifPresent(note -> declarees().stream().filter(source -> codes.contains(source.code()))
                .forEach(source -> lues.put(source.code(), OrigineDuPreremplissage.extrait(source.code(),
                        source.libelle(), LECTURES.get(source.code()).apply(note, fuseau), note.realiseeA()))));
        return lues;
    }

    /** La permission de consulter le dossier, exercée dans sa portée d'équipe; hors de l'une ou l'autre, rien. */
    private boolean lisible(ContexteAutorisation contexte, IdentifiantUsager usager) {
        if (!contexte.possedePermission("dossier-sante.dossier.consulter", Role.ROLE_TS_INTERVENANT,
                Role.ROLE_TS_PILOTAGE)) {
            return false;
        }
        try {
            portee.exiger(contexte, CONSULTER, usager);
            return true;
        } catch (AccesRefuse horsDeSaPortee) {
            return false;
        }
    }
}
