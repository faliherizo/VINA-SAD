package ca.vinaitsolution.telesoin.application.intervention;

import ca.vinaitsolution.telesoin.application.chronologie.LectureDUneRubrique;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.chronologie.ComplementDElement;
import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.ModificationDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.Prestation;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.Signalement;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLHistorique;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLaChronologie;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.intervention.AddendaDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.DepotInterventions;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Les notes d'intervention dans la chronologie et l'historique du dossier (critères 3.4, 3.6 et 4.6 du
 * Devis, ADR-0042), avec le service au titre duquel l'intervention a été faite, sous les droits de leur
 * propre lecture : la consultation du dossier et la portée d'équipe sur l'usager
 * ({@link DocumenterUneIntervention#notesDe}).
 *
 * <p>Chaque note garde ses liens : la rectification renvoie à la note qu'elle corrige, avec son motif; la
 * note corrigée reste lisible, signalée « rectifiée depuis »; les addenda se lisent sous leur note; la
 * note tardive est signalée selon le seuil de l'établissement. Rien n'est recopié.
 *
 * <p>Les deux cents notes les plus récentes, comme une page pleine de l'écran des notes : au-delà, l'écran
 * des notes reste la lecture complète (limite consignée à l'ADR-0042).
 */
public class NotesAuDossier implements SourceDeLaChronologie, SourceDeLHistorique {

    static final int NOTES_LUES = Pagination.TAILLE_MAXIMALE;
    private static final String CONSULTER = "dossier-sante.dossier.consulter";
    private static final RubriqueDuDossier RUBRIQUE = RubriqueDuDossier.NOTE_D_INTERVENTION;

    private final DepotInterventions depot;
    private final ConsulterLesReferentiels referentiels;
    private final PorteeDAccesAuDossier portee;
    private final SeuilDeNoteTardive seuil;

    public NotesAuDossier(DepotInterventions depot, ConsulterLesReferentiels referentiels,
                          PorteeDAccesAuDossier portee, SeuilDeNoteTardive seuil) {
        this.depot = depot;
        this.referentiels = referentiels;
        this.portee = portee;
        this.seuil = seuil;
    }

    @Override
    public CleDeModule module() {
        return new CleDeModule(SeuilDeNoteTardive.MODULE);
    }

    @Override
    public Set<RubriqueDuDossier> rubriques() {
        return Set.of(RUBRIQUE);
    }

    @Override
    public boolean estLisible(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.estLisible(() -> exigerLaLecture(contexte, usager));
    }

    @Override
    public List<ElementDeChronologie> elements(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.siLisible(() -> exigerLaLecture(contexte, usager), () -> {
            return elements(lire(contexte, usager), contexte, usager);
        });
    }

    private List<ElementDeChronologie> elements(Lecture lecture, ContexteAutorisation contexte,
                                                IdentifiantUsager usager) {
        Set<UUID> rectifiees = lecture.notes().stream().map(NoteIntervention::noteRectifiee)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        Duration tardive = seuil.seuil(contexte, usager);
        return lecture.notes().stream().map(note -> element(note, lecture, rectifiees, tardive)).toList();
    }

    @Override
    public List<ModificationDuDossier> modifications(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.siLisible(() -> exigerLaLecture(contexte, usager), () -> {
            Lecture lecture = lire(contexte, usager);
            List<ModificationDuDossier> modifications = new ArrayList<>();
            for (NoteIntervention note : lecture.notes()) {
                String objet = "Note d'intervention — " + lecture.type(note);
                if (note.estRectification()) {
                    modifications.add(new ModificationDuDossier(new ElementDeChronologie.Reference(
                            note.identifiant().toString(), RUBRIQUE), new ModificationDuDossier.Description(objet,
                            List.of("Note rectificative consignée", "Motif : " + motif(note))), note.auteur(), note.consigneeA()));
                }
                lecture.addendaDe(note).forEach(addenda -> modifications.add(new ModificationDuDossier(
                        new ElementDeChronologie.Reference(addenda.identifiant().toString(), RUBRIQUE),
                        new ModificationDuDossier.Description(objet, List.of("Addenda : " + addenda.texte())),
                        addenda.auteur(), addenda.consigneA())));
            }
            return modifications;
        });
    }

    private void exigerLaLecture(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission("dossier-sante.dossier.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        portee.exiger(contexte, CONSULTER, usager);
    }

    private Lecture lire(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return lire(contexte, usager, depot.notesDe(contexte, usager, new Pagination(0, NOTES_LUES)).elements());
    }

    /** Toutes les notes, page après page : l'export du dossier n'a pas de plafond (ADR-0113). */
    @Override
    public List<ElementDeChronologie> tousLesElements(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.siLisible(() -> exigerLaLecture(contexte, usager), () -> {
            List<NoteIntervention> toutes = new java.util.ArrayList<>();
            for (int page = 0; toutes.size() == page * NOTES_LUES; page++) {
                toutes.addAll(depot.notesDe(contexte, usager, new Pagination(page, NOTES_LUES)).elements());
            }
            return elements(lire(contexte, usager, toutes), contexte, usager);
        });
    }

    private Lecture lire(ContexteAutorisation contexte, IdentifiantUsager usager, List<NoteIntervention> notes) {
        Map<UUID, List<AddendaDeNote>> addenda = depot.addendaDe(contexte,
                notes.stream().map(NoteIntervention::identifiant).toList()).stream()
                .collect(Collectors.groupingBy(AddendaDeNote::note));
        return new Lecture(notes, addenda, referentiels.resolveur(contexte.etablissement(),
                NoteIntervention.REFERENTIEL_DU_TYPE), referentiels.resolveur(contexte.etablissement(),
                NoteIntervention.REFERENTIEL_DU_SERVICE));
    }

    private static ElementDeChronologie element(NoteIntervention note, Lecture lecture, Set<UUID> rectifiees,
                                                Duration tardive) {
        ElementDeChronologie element = ElementDeChronologie.de(
                new ElementDeChronologie.Reference(note.identifiant().toString(), RUBRIQUE),
                new ElementDeChronologie.Contenu(lecture.type(note), note.resume()),
                new ElementDeChronologie.Imputation(note.auteur(), Optional.empty(), note.realiseeA(),
                        note.consigneeA()));
        element = element.porte(lecture.prestation(note));
        if (note.estTardive(tardive)) {
            element = element.signale(Signalement.TARDIVE);
        }
        if (rectifiees.contains(note.identifiant())) {
            element = element.signale(Signalement.RECTIFIEE);
        }
        if (note.estRectification()) {
            element = element.signale(Signalement.RECTIFICATION).lie(note.noteRectifiee().toString())
                    .complete(new ComplementDElement("Motif de la rectification", motif(note), note.auteur(),
                            note.consigneeA()));
        }
        for (AddendaDeNote addenda : lecture.addendaDe(note)) {
            element = element.complete(new ComplementDElement("Addenda", addenda.texte(), addenda.auteur(),
                    addenda.consigneA()));
        }
        return element;
    }

    /** Une rectification consignée avant que le motif ne soit exigé n'en a pas : on le dit, sans l'inventer. */
    private static String motif(NoteIntervention note) {
        return note.motifRectification() == null ? "aucun motif consigné" : note.motifRectification();
    }

    /** Les notes lues, leurs addenda, et le libellé de chaque type et de chaque service. */
    private record Lecture(List<NoteIntervention> notes, Map<UUID, List<AddendaDeNote>> addenda,
                           Function<IdentifiantValeur, ValeurDeReferentiel> types,
                           Function<IdentifiantValeur, ValeurDeReferentiel> services) {

        String type(NoteIntervention note) {
            return types.apply(note.type()).libelles().francais();
        }

        /** Le service de la note, que le filtre « service » retient (critère 3.6); aucun s'il n'a pas été précisé. */
        Prestation prestation(NoteIntervention note) {
            return note.service().map(services).map(service -> Prestation.duService(new Prestation.Valeur(
                    service.id().valeur().toString(), service.libelles().francais()))).orElse(Prestation.AUCUNE);
        }

        List<AddendaDeNote> addendaDe(NoteIntervention note) {
            return addenda.getOrDefault(note.identifiant(), List.of());
        }
    }
}
