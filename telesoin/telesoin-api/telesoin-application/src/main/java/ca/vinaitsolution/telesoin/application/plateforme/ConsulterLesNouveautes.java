package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.plateforme.DepotNotesDeLivraison;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotNotesDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.Nouveautes;
import ca.vinaitsolution.telesoin.domain.plateforme.SourceDeLaVersion;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * FONC-S12 — toute personne connectée voit la version servie et ce que les livraisons ont apporté
 * (Contrat 10.17, 10.21).
 *
 * <p>Aucune habilitation particulière : la version et les notes ne portent sur aucun dossier, et un
 * usager a autant de raisons qu'un pilote de savoir ce qui a changé dans l'outil qu'il utilise.
 *
 * <p>Devis 15.3 (ADR-0038) — elle y lit aussi les notes de version publiées et parues, avant leur
 * date d'effet comme après : un brouillon, ou une note dont la date de publication n'est pas venue,
 * n'y paraît pas.
 */
public class ConsulterLesNouveautes {

    private final SourceDeLaVersion version;
    private final DepotNotesDeLivraison notes;
    private final DepotNotesDeVersion notesDeVersion;
    private final Clock calendrier;

    /** @param calendrier horloge de la plateforme, à son fuseau */
    public ConsulterLesNouveautes(SourceDeLaVersion version, DepotNotesDeLivraison notes,
                                  DepotNotesDeVersion notesDeVersion, Clock calendrier) {
        this.version = version;
        this.notes = notes;
        this.notesDeVersion = notesDeVersion;
        this.calendrier = calendrier;
    }

    public Nouveautes executer() {
        LocalDate aujourdHui = aujourdHui();
        List<NoteDeVersion> parues = notesDeVersion.toutes().stream()
                .filter(note -> note.estParueLe(aujourdHui)).toList();
        return new Nouveautes(version.versionServie(), notes.toutes(), parues);
    }

    /** Le jour au calendrier de la plateforme, qui dit si une annonce est en vigueur. */
    public LocalDate aujourdHui() {
        return LocalDate.now(calendrier);
    }
}
