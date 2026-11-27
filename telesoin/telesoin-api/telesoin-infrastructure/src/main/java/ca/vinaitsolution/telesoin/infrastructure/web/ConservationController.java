package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.conservation.ConsulterLesArchives;
import ca.vinaitsolution.telesoin.application.conservation.EpurerSelonLeCalendrier;
import ca.vinaitsolution.telesoin.application.conservation.GererLeCalendrierDeConservation;
import ca.vinaitsolution.telesoin.application.conservation.GererLesGelsDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.ActeDeGel;
import ca.vinaitsolution.telesoin.domain.conservation.ActionALEcheance;
import ca.vinaitsolution.telesoin.domain.conservation.DureeDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.PointDeDepart;
import ca.vinaitsolution.telesoin.domain.conservation.TermesDeLaRegle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Conservation, gel et épuration (critère 16.19 du Devis, ADR-0036) : le calendrier de conservation
 * versionné, les gels, les propositions d'épuration, leur approbation par une autre personne et leur
 * rapport d'exécution. Les droits se décident par permission dans les cas d'utilisation; rien ne se
 * modifie ni ne se retire : une levée, une décision ou une version est une ligne de plus.
 *
 * <p>Les dossiers archivés (ADR-0092) se listent et leur paquet scellé se relit ici. Le calendrier rend aussi les
 * réglages d'archivage de l'établissement (durée et lieu, ADR-0138) et, pour chaque catégorie de pièces jointes, si sa
 * règle l'emporte sur celle du dossier; chaque archive listée dit sa durée et son lieu.
 */
@RestController
@RequestMapping("/api/conservation")
public class ConservationController {

    private final GererLeCalendrierDeConservation calendrier;
    private final GererLesGelsDeConservation gels;
    private final EpurerSelonLeCalendrier epurations;
    private final ConsulterLesArchives archives;
    private final FournisseurContexte fournisseurContexte;

    public ConservationController(Conservation conservation, FournisseurContexte fournisseurContexte) {
        this.calendrier = conservation.calendrier();
        this.gels = conservation.gels();
        this.epurations = conservation.epurations();
        this.archives = conservation.archives();
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Les cas d'utilisation de la conservation, réunis pour le contrôleur. */
    @Component
    public record Conservation(GererLeCalendrierDeConservation calendrier, GererLesGelsDeConservation gels,
                               EpurerSelonLeCalendrier epurations, ConsulterLesArchives archives) {
    }

    /**
     * {@code dureeMois} vide et {@code permanente} faux : la durée reste « à fixer par l'établissement ».
     * {@code aLEcheance} vide : détruire, comme avant l'archivage (ADR-0092).
     */
    public record DemandeDeRegle(@NotNull UUID categorie,
                                @Min(1) @Max(DureeDeConservation.MOIS_MAXIMUM) Integer dureeMois,
                                boolean permanente, @NotNull PointDeDepart pointDeDepart,
                                @NotNull LocalDate enVigueurLe,
                                @NotBlank @Size(max = TermesDeLaRegle.LONGUEUR_DE_LA_REFERENCE)
                                String referenceDApprobation, ActionALEcheance aLEcheance) {
    }

    /** Un gel vise un usager ou une catégorie : l'un des deux exactement. */
    public record DemandeDeGel(UUID usager, UUID categorie,
                               @NotBlank @Size(max = ActeDeGel.LONGUEUR_DU_MOTIF) String motif,
                               @NotBlank @Size(max = ActeDeGel.LONGUEUR_DE_L_AUTORITE) String autorite) {

        @AssertTrue(message = "Un gel vise soit un usager, soit une catégorie de conservation.")
        public boolean isCibleUnique() {
            return (usager == null) != (categorie == null);
        }
    }

    public record DemandeDeLevee(@NotBlank @Size(max = ActeDeGel.LONGUEUR_DU_MOTIF) String motif,
                                 @NotBlank @Size(max = ActeDeGel.LONGUEUR_DE_L_AUTORITE) String autorite) {
    }

    public record DemandeDApprobation(@Size(max = 1000) String motif) {
    }

    public record DemandeDeRefus(@NotBlank @Size(max = 1000) String motif) {
    }

    @GetMapping("/calendrier")
    public GererLeCalendrierDeConservation.VueCalendrier calendrier(HttpServletRequest requete) {
        return calendrier.consulter(contexte(requete));
    }

    @PostMapping("/calendrier")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse consignerUneRegle(HttpServletRequest requete,
                                                           @Valid @RequestBody DemandeDeRegle demande) {
        UUID version = calendrier.consigner(contexte(requete), new GererLeCalendrierDeConservation.NouvelleRegle(
                demande.categorie(), demande.dureeMois(), demande.permanente(), demande.pointDeDepart(),
                demande.enVigueurLe(), demande.referenceDApprobation(), demande.aLEcheance()));
        return new EspaceUsagerController.Accuse(version.toString(), "Version de la règle consignée.");
    }

    @GetMapping("/gels")
    public List<GererLesGelsDeConservation.VueGel> gels(HttpServletRequest requete) {
        return gels.lister(contexte(requete));
    }

    @PostMapping("/gels")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse poserUnGel(HttpServletRequest requete, @Valid @RequestBody DemandeDeGel demande) {
        ContexteAutorisation contexte = contexte(requete);
        GererLesGelsDeConservation.Motifs motifs = new GererLesGelsDeConservation.Motifs(demande.motif(),
                demande.autorite());
        UUID gel = demande.usager() != null
                ? gels.gelerLUsager(contexte, new IdentifiantUsager(demande.usager()), motifs)
                : gels.gelerLaCategorie(contexte, demande.categorie(), motifs);
        return new EspaceUsagerController.Accuse(gel.toString(), "Gel posé : aucune épuration n'atteint plus ce qu'il vise.");
    }

    @PostMapping("/gels/{gel}/levee")
    public EspaceUsagerController.Accuse leverUnGel(HttpServletRequest requete, @PathVariable UUID gel,
                                                    @Valid @RequestBody DemandeDeLevee demande) {
        gels.lever(contexte(requete), gel, new GererLesGelsDeConservation.Motifs(demande.motif(), demande.autorite()));
        return new EspaceUsagerController.Accuse(gel.toString(), "Gel levé.");
    }

    @GetMapping("/epurations")
    public List<EpurerSelonLeCalendrier.VueResume> epurations(HttpServletRequest requete) {
        return epurations.lister(contexte(requete));
    }

    @PostMapping("/epurations")
    @ResponseStatus(HttpStatus.CREATED)
    public EpurerSelonLeCalendrier.VueEpuration proposer(HttpServletRequest requete) {
        return epurations.proposer(contexte(requete));
    }

    @GetMapping("/epurations/{epuration}")
    public EpurerSelonLeCalendrier.VueEpuration epuration(HttpServletRequest requete, @PathVariable UUID epuration) {
        return epurations.consulter(contexte(requete), epuration);
    }

    @PostMapping("/epurations/{epuration}/approbation")
    public EpurerSelonLeCalendrier.VueEpuration approuver(HttpServletRequest requete, @PathVariable UUID epuration,
                                                          @Valid @RequestBody DemandeDApprobation demande) {
        return epurations.approuver(contexte(requete), epuration, demande.motif());
    }

    @PostMapping("/epurations/{epuration}/refus")
    public EpurerSelonLeCalendrier.VueEpuration refuser(HttpServletRequest requete, @PathVariable UUID epuration,
                                                        @Valid @RequestBody DemandeDeRefus demande) {
        return epurations.refuser(contexte(requete), epuration, demande.motif());
    }

    @GetMapping("/archives")
    public List<ConsulterLesArchives.VueArchive> archives(HttpServletRequest requete) {
        return archives.lister(contexte(requete));
    }

    /** Le paquet d'archive tel qu'il a été scellé (ADR-0092); sa relecture est journalisée, l'usager nommé. */
    @GetMapping("/archives/{usager}/paquet")
    public ResponseEntity<byte[]> paquet(HttpServletRequest requete, @PathVariable UUID usager) {
        ConsulterLesArchives.Paquet paquet = archives.telecharger(contexte(requete), new IdentifiantUsager(usager));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(paquet.typeDuContenu()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(paquet.nomDuFichier(), StandardCharsets.UTF_8).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("X-Content-Type-Options", "nosniff")
                .body(paquet.octets());
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
