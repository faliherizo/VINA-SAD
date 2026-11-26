package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.plateforme.ConsulterLesNouveautes;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.plateforme.ContenuDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeLivraison;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.Nouveautes;
import ca.vinaitsolution.telesoin.domain.plateforme.PublicDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.RubriqueDeNote;
import ca.vinaitsolution.telesoin.domain.plateforme.VersionDeLApplication;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * FONC-S12 — version servie et notes de livraison, pour l'écran « Nouveautés » et « Mon compte »; Devis
 * 15.3 (ADR-0038) — et les notes de version parues, avant leur date d'effet comme après.
 *
 * <p>Ouvert à toute session : la version ne porte sur aucun dossier (voir ConfigurationSecurite).
 */
@RestController
@RequestMapping("/api/nouveautes")
public class NouveautesController {

    private final ConsulterLesNouveautes consulter;

    public NouveautesController(ConsulterLesNouveautes consulter) {
        this.consulter = consulter;
    }

    /**
     * Version telle que la construction l'a dite. {@code commit} et {@code construiteLe} valent
     * {@code null} en JSON quand la construction ne les connaît pas : l'écran l'écrit en toutes
     * lettres plutôt que d'afficher une valeur.
     */
    public record VueVersion(String numero, String commit, Instant construiteLe) {
        static VueVersion de(VersionDeLApplication version) {
            return new VueVersion(version.numero(), version.commit().orElse(null),
                    version.construiteLe().orElse(null));
        }
    }

    public record VueNote(LocalDate date, String commit, String titre, List<String> references) {
        static VueNote de(NoteDeLivraison note) {
            return new VueNote(note.date(), note.commit(), note.titre(), note.references());
        }
    }

    public record VueElementDeNote(RubriqueDeNote rubrique, PublicDeLaNote publicVise, String texte) {
    }

    /**
     * Devis 15.3 (ADR-0038) — une note de version parue. {@code enVigueur} est faux tant que la date
     * d'effet n'est pas venue, au calendrier de la plateforme : l'écran l'annonce « à venir ».
     *
     * <p>Critère 1.2 (ADR-0122) : la note se lit en anglais quand la personne l'a choisi et que l'exploitation l'a
     * rédigée entière en anglais; sinon en français. {@code langue} dit laquelle — rien n'est traduit automatiquement.
     */
    public record VueNoteDeVersion(String numeroDeVersion, String titre, LocalDate publieeLe, LocalDate dateDEffet,
                                   boolean enVigueur, List<VueElementDeNote> elements, String langue) {
        static VueNoteDeVersion de(NoteDeVersion note, LocalDate aujourdHui, LangueDeLibelle demandee) {
            ContenuDeLaNote contenu = note.contenu();
            boolean anglais = ANGLAIS.equals(demandee) && contenu.estRedigeeEnAnglais();
            return new VueNoteDeVersion(contenu.numeroDeVersion(), anglais ? contenu.titreAnglais() : contenu.titre(),
                    contenu.publicationPrevueLe(), contenu.dateDEffet(), note.estEnVigueurLe(aujourdHui),
                    contenu.elements().stream().map(element -> new VueElementDeNote(element.rubrique(),
                            element.publicVise(), anglais ? element.texteAnglais() : element.texte())).toList(),
                    (anglais ? ANGLAIS : LangueDeLibelle.FRANCAIS).code());
        }
    }

    private static final LangueDeLibelle ANGLAIS = new LangueDeLibelle("en");

    public record VueNouveautes(VueVersion version, List<VueNote> notes, List<VueNoteDeVersion> notesDeVersion) {
    }

    /** Les notes de livraison viennent de l'historique des changements : elles restent rédigées en français. */
    @GetMapping
    public VueNouveautes consulter(@RequestHeader(name = "Accept-Language", required = false) String langue) {
        LangueDeLibelle demandee = LangueDeLibelle.depuisEtiquette(langue);
        Nouveautes nouveautes = consulter.executer();
        LocalDate aujourdHui = consulter.aujourdHui();
        return new VueNouveautes(VueVersion.de(nouveautes.version()),
                nouveautes.notes().stream().map(VueNote::de).toList(),
                nouveautes.annonces().stream().map(note -> VueNoteDeVersion.de(note, aujourdHui, demandee)).toList());
    }
}
