package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.ContenuDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotNotesDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.ElementDeNote;
import ca.vinaitsolution.telesoin.domain.plateforme.EtatDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersionInvalide;
import ca.vinaitsolution.telesoin.domain.plateforme.PublicDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.RubriqueDeNote;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Devis 15.3 (ADR-0038) — l'exploitation rédige la note d'une mise à jour, puis la publie avant sa
 * date d'effet : elle paraît alors dans l'écran « Nouveautés » de toute personne connectée.
 *
 * <p>Réservé à l'exploitation de la plateforme : une note de version annonce une mise à jour de la
 * plateforme, commune à tous les établissements. Le super-administrateur n'a pas de permission
 * d'établissement; la vérification reste par rôle codé, comme pour les modules
 * ({@code plateforme.notes-de-version.rediger} est réservée à l'exploitation).
 *
 * <p>« Aujourd'hui » est le jour au calendrier de la plateforme : une mise à jour se déploie une fois
 * pour tous les établissements.
 */
public class RedigerLesNotesDeVersion {

    private final DepotNotesDeVersion depot;
    private final Clock calendrier;
    private final Supplier<UUID> identifiants;

    /** @param calendrier horloge de la plateforme, à son fuseau */
    public RedigerLesNotesDeVersion(DepotNotesDeVersion depot, Clock calendrier, Supplier<UUID> identifiants) {
        this.depot = depot;
        this.calendrier = calendrier;
        this.identifiants = identifiants;
    }

    /** Un élément tel que saisi, avec sa version anglaise facultative (critère 1.2, ADR-0122). */
    public record ElementSaisi(RubriqueDeNote rubrique, PublicDeLaNote publicVise, String texte, String texteAnglais) {

        public ElementSaisi(RubriqueDeNote rubrique, PublicDeLaNote publicVise, String texte) {
            this(rubrique, publicVise, texte, null);
        }
    }

    /** Une note telle que saisie : le domaine en décide la validité. */
    public record Redaction(String numeroDeVersion, String titre, LocalDate publicationPrevueLe, LocalDate dateDEffet,
                            List<ElementSaisi> elements, String titreAnglais) {

        public Redaction(String numeroDeVersion, String titre, LocalDate publicationPrevueLe, LocalDate dateDEffet,
                         List<ElementSaisi> elements) {
            this(numeroDeVersion, titre, publicationPrevueLe, dateDEffet, elements, null);
        }
    }

    /** @param texteAnglais {@code null} si l'élément n'a pas de version anglaise */
    public record VueElement(RubriqueDeNote rubrique, PublicDeLaNote publicVise, String texte, String texteAnglais) {
    }

    /**
     * @param publieePar {@code null} pour un brouillon
     * @param publieeA   {@code null} pour un brouillon
     * @param titreAnglais {@code null} si la note n'a pas de titre anglais
     * @param redigeeEnAnglais titre et éléments ont leur version anglaise : la note se lit en anglais
     */
    public record VueNoteDeVersion(UUID identifiant, String numeroDeVersion, String titre,
                                   LocalDate publicationPrevueLe, LocalDate dateDEffet, EtatDeLaNote etat,
                                   String redigeePar, Instant redigeeA, String publieePar, Instant publieeA,
                                   List<VueElement> elements, String titreAnglais, boolean redigeeEnAnglais) {

        public static VueNoteDeVersion de(NoteDeVersion note) {
            ContenuDeLaNote contenu = note.contenu();
            return new VueNoteDeVersion(note.identifiant(), contenu.numeroDeVersion(), contenu.titre(),
                    contenu.publicationPrevueLe(), contenu.dateDEffet(), note.etat(), note.redaction().par(),
                    note.redaction().a(), note.publication().map(NoteDeVersion.Signature::par).orElse(null),
                    note.publication().map(NoteDeVersion.Signature::a).orElse(null),
                    contenu.elements().stream().map(element -> new VueElement(element.rubrique(),
                            element.publicVise(), element.texte(), element.texteAnglais())).toList(),
                    contenu.titreAnglais(), contenu.estRedigeeEnAnglais());
        }
    }

    public List<VueNoteDeVersion> lister(ContexteAutorisation contexte) {
        exigerExploitation(contexte);
        return depot.toutes().stream().map(VueNoteDeVersion::de).toList();
    }

    @Journalise(ActeJournalise.REDIGER_UNE_NOTE_DE_VERSION)
    public VueNoteDeVersion rediger(ContexteAutorisation contexte, Redaction redaction) {
        exigerExploitation(contexte);
        NoteDeVersion note = NoteDeVersion.rediger(identifiants.get(), contenu(redaction),
                new NoteDeVersion.Signature(contexte.identifiantUtilisateur(), calendrier.instant()));
        exigerNumeroLibre(note);
        depot.enregistrer(note);
        return VueNoteDeVersion.de(note);
    }

    @Journalise(ActeJournalise.REDIGER_UNE_NOTE_DE_VERSION)
    public VueNoteDeVersion modifier(ContexteAutorisation contexte, UUID identifiant, Redaction redaction) {
        exigerExploitation(contexte);
        NoteDeVersion modifiee = charger(identifiant).modifier(contenu(redaction));
        exigerNumeroLibre(modifiee);
        depot.enregistrer(modifiee);
        return VueNoteDeVersion.de(modifiee);
    }

    @Journalise(ActeJournalise.PUBLIER_UNE_NOTE_DE_VERSION)
    public VueNoteDeVersion publier(ContexteAutorisation contexte, UUID identifiant) {
        exigerExploitation(contexte);
        NoteDeVersion publiee = charger(identifiant).publier(
                new NoteDeVersion.Signature(contexte.identifiantUtilisateur(), calendrier.instant()),
                LocalDate.now(calendrier));
        depot.enregistrer(publiee);
        return VueNoteDeVersion.de(publiee);
    }

    private static void exigerExploitation(ContexteAutorisation contexte) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
    }

    private NoteDeVersion charger(UUID identifiant) {
        return depot.parIdentifiant(identifiant).orElseThrow(() ->
                new RessourceIntrouvable("refus.application.plateforme.aucune-note-version-sous-identifiant",
                        "Aucune note de version sous l'identifiant « {{identifiant}} ».",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
    }

    /* Une version, une note : deux annonces divergentes laisseraient choisir celle qu'on préfère croire. */
    private void exigerNumeroLibre(NoteDeVersion note) {
        String numero = note.contenu().numeroDeVersion();
        boolean prise = depot.toutes().stream().anyMatch(autre -> !autre.identifiant().equals(note.identifiant())
                && autre.contenu().numeroDeVersion().equalsIgnoreCase(numero));
        if (prise) {
            throw new NoteDeVersionInvalide("refus.application.plateforme.note-annonce-version",
                    "Une note annonce déjà la version {{numero}}.",
                    ParametreDeRefus.texte("numero", String.valueOf(numero)));
        }
    }

    private static ContenuDeLaNote contenu(Redaction redaction) {
        List<ElementSaisi> saisis = redaction.elements() == null ? List.of() : redaction.elements();
        return new ContenuDeLaNote(redaction.numeroDeVersion(), redaction.titre(), redaction.publicationPrevueLe(),
                redaction.dateDEffet(), saisis.stream()
                .map(saisi -> new ElementDeNote(saisi.rubrique(), saisi.publicVise(), saisi.texte(),
                        saisi.texteAnglais())).toList(), redaction.titreAnglais());
    }
}
